"""Validate converted PHENIKAA, stage writable labels, and fine-tune the author's fork."""
from __future__ import annotations

import hashlib
import importlib.metadata
import json
import math
import os
import shutil
import subprocess
import sys
from collections import Counter
from pathlib import Path

NAMES = {0: "Car", 1: "Rider", 2: "Pedestrian"}


def matching_pairs(iou, true_classes, pred_classes, threshold=0.5):
    """Recover exact GT/pred pairs using the pinned fork's detection matching order."""
    import numpy as np
    masked = np.asarray(iou) * (np.asarray(true_classes)[:, None] == np.asarray(pred_classes)[None])
    pairs = np.asarray(np.nonzero(masked >= threshold)).T
    if len(pairs) > 1:
        pairs = pairs[masked[pairs[:, 0], pairs[:, 1]].argsort()[::-1]]
        pairs = pairs[np.unique(pairs[:, 1], return_index=True)[1]]
        pairs = pairs[np.unique(pairs[:, 0], return_index=True)[1]]
    return pairs


def validation_types():
    """Adapt validation only; never modify the author's head or training loss."""
    import numpy as np
    from copy import copy
    from ultralytics.models.yolo.distance.train import DistTrainer
    from ultralytics.models.yolo.distance.val import DistValidator
    from ultralytics.utils.metrics import DetMetrics, DistMetrics, box_iou

    class CheckedMetrics(DistMetrics):
        @property
        def fitness(self):
            mae = float(self._mean_dist_met[0, 0])
            # Original fork uses MAE=-1 when nothing matches, producing infinite
            # fitness and potentially selecting that epoch forever as best.pt.
            if mae < 0 or not math.isfinite(mae):
                return float(DetMetrics.fitness.fget(self))
            return super().fitness

        def process(self, *args, **kwargs):
            # Fork never resets depth metrics between validations; an epoch with
            # no depth match would otherwise reuse the previous epoch's MAE.
            self._mean_dist_met.fill(-1)
            pred = np.concatenate(self.stats["pred_dist"])
            target = np.concatenate(self.stats["target_dist"])
            valid = np.isfinite(pred) & np.isfinite(target) & (target > 0)
            self.distance_counts = {"gt_objects": sum(len(x) for x in self.stats["target_cls"]),
                                    "matched_valid_depth": int(valid.sum())}
            return super().process(*args, **kwargs)

    class CheckedValidator(DistValidator):
        def __init__(self, *args, **kwargs):
            super().__init__(*args, **kwargs)
            self.metrics = CheckedMetrics()

        def _process_batch(self, preds, batch):
            result = super()._process_batch(preds, batch)
            # Use the SAME one-to-one pairs as TP@0.5, including IoU ties;
            # avoid independently selecting GT with argmax for each prediction.
            for key in ("pred_dist", "target_dist"):
                result[key][:] = np.nan
            result["target_cls_pred"][:] = -1
            iou = box_iou(batch["bboxes"], preds["bboxes"]).cpu().numpy()
            pairs = matching_pairs(iou, batch["cls"].cpu().numpy(), preds["cls"].cpu().numpy())
            for gi, pi in pairs:
                depth = float(preds["distances"][pi].item()) * float(self.args.max_dist)
                target = float(batch["distances"][gi, -1].item())
                if math.isfinite(depth) and math.isfinite(target) and target > 0:
                    result["pred_dist"][pi] = depth
                    result["target_dist"][pi] = target
                    result["target_cls_pred"][pi] = int(batch["cls"][gi].item())
            return result

    class CheckedTrainer(DistTrainer):
        def get_validator(self):
            self.loss_names = "box_loss", "dist_loss", "cls_loss", "dfl_loss"
            return CheckedValidator(self.test_loader, save_dir=self.save_dir, args=copy(self.args),
                                    _callbacks=self.callbacks)

    return CheckedTrainer, CheckedValidator, CheckedMetrics


def validate_dataset(root):
    root = Path(root)
    manifest = json.loads((root / "manifest.json").read_text(encoding="utf-8-sig"))
    declared = json.loads((root / "split_sequences.json").read_text(encoding="utf-8-sig"))
    metadata = json.loads((root / "conversion.json").read_text(encoding="utf-8-sig"))
    if {int(k): v for k, v in metadata["names"].items()} != NAMES:
        raise ValueError("Class order must be Car=0, Rider=1, Pedestrian=2")
    if metadata.get("distance") != "Z_camera_metres" or metadata.get("max_dist") != 100.0:
        raise ValueError("Expected Z_camera labels in metres, max_dist=100")
    if set(declared) != {"train", "val", "test"} or any(not v for v in declared.values()):
        raise ValueError("Need three nonempty sequence splits")
    sequence_sets = {key: set(value) for key, value in declared.items()}
    for a, b in (("train", "val"), ("train", "test"), ("val", "test")):
        if sequence_sets[a] & sequence_sets[b]:
            raise ValueError(f"Sequence leakage: {a}/{b}")
    stats, seen, frames, covered = Counter(), set(), set(), set()
    for item in manifest:
        split, relative = item["split"], Path(item["image"])
        if split not in sequence_sets or item["sequence"] not in sequence_sets[split]:
            raise ValueError("Manifest/split sequence mismatch")
        if relative.is_absolute() or ".." in relative.parts or relative.parts[:2] != ("images", split):
            raise ValueError(f"Unsafe image path: {relative}")
        if relative.as_posix() in seen or (item["sequence"], item["frame"]) in frames:
            raise ValueError("Duplicate image/frame in manifest")
        seen.add(relative.as_posix())
        frames.add((item["sequence"], item["frame"]))
        covered.add((split, item["sequence"]))
        image = root / relative
        label = root / "labels" / split / relative.with_suffix(".txt").name
        if not image.is_file() or not label.is_file():
            raise FileNotFoundError(f"Missing image/label pair: {image}")
        rows = [line.split() for line in label.read_text(encoding="utf-8-sig").splitlines() if line.strip()]
        if len(rows) != item["objects"]:
            raise ValueError(f"Manifest object count mismatch: {label}")
        for line_no, parts in enumerate(rows, 1):
            if len(parts) != 8:
                raise ValueError(f"{label}:{line_no}: expected 8 columns, got {len(parts)}")
            values = [float(v) for v in parts]
            cls, x, y, w, h, dx, dy, dz = values
            if not all(math.isfinite(v) for v in values):
                raise ValueError(f"Nonfinite label: {label}:{line_no}")
            if cls not in NAMES or cls != int(cls) or not (0 < dz <= 100):
                raise ValueError(f"Invalid class/depth: {label}:{line_no}")
            if not (0 <= x <= 1 and 0 <= y <= 1 and 0 < w <= 1 and 0 < h <= 1):
                raise ValueError(f"Invalid normalized bbox: {label}:{line_no}")
            if x-w/2 < -1e-6 or y-h/2 < -1e-6 or x+w/2 > 1+1e-6 or y+h/2 > 1+1e-6:
                raise ValueError(f"Bbox extends beyond image: {label}:{line_no}")
            stats[f"{split}:{NAMES[int(cls)]}"] += 1
        stats[f"{split}:images"] += 1
    expected_covered = {(split, seq) for split, seqs in declared.items() for seq in seqs}
    if covered != expected_covered:
        raise ValueError("Some declared sequences have no frames")
    for split in declared:
        actual = {p.relative_to(root).as_posix() for p in (root / "images" / split).iterdir() if p.is_file()}
        expected = {p for p in seen if p.startswith(f"images/{split}/")}
        if actual != expected:
            raise ValueError(f"Unlisted images/stale manifest in {split}")
        if sum(stats[f"{split}:{name}"] for name in NAMES.values()) == 0:
            raise ValueError(f"No target objects in {split}")
    return dict(stats)


def stage_dataset(root, output):
    """YOLO caches labels next to labels/. Kaggle inputs are read-only."""
    root, output = Path(root).resolve(), Path(output).resolve()
    if root == output:
        return root
    if output.exists():
        raise FileExistsError(f"Choose a fresh staged dataset directory: {output}")
    output.mkdir(parents=True)
    # Copy tiny labels; symlink images individually in a writable images directory.
    shutil.copytree(root / "labels", output / "labels", ignore=shutil.ignore_patterns("*.cache"))
    for split in ("train", "val", "test"):
        target = output / "images" / split
        target.mkdir(parents=True)
        for image in (root / "images" / split).iterdir():
            if image.is_file():
                (target / image.name).symlink_to(image.resolve())
    for filename in ("manifest.json", "split_sequences.json", "conversion.json"):
        shutil.copy2(root / filename, output / filename)
    return output


def make_smoke_dataset(root, output, limit_per_split=16):
    """Small positive subset of EACH split, so smoke validation is also fast."""
    root, output = Path(root).resolve(), Path(output).resolve()
    if output.exists():
        raise FileExistsError(output)
    manifest = json.loads((root / "manifest.json").read_text())
    subset = []
    for split in ("train", "val", "test"):
        candidates = [row for row in manifest if row["split"] == split]
        # Prefer positive frames, retaining negatives if there are few positives.
        candidates.sort(key=lambda row: row["objects"] == 0)
        subset.extend(candidates[:limit_per_split])
    declared = {split: sorted({row["sequence"] for row in subset if row["split"] == split})
                for split in ("train", "val", "test")}
    for split in declared:
        (output / "images" / split).mkdir(parents=True)
        (output / "labels" / split).mkdir(parents=True)
    for row in subset:
        image = Path(row["image"])
        (output / image).symlink_to(root / image)
        relative_label = Path("labels") / row["split"] / image.with_suffix(".txt").name
        shutil.copy2(root / relative_label, output / relative_label)
    (output / "manifest.json").write_text(json.dumps(subset), encoding="utf-8")
    (output / "split_sequences.json").write_text(json.dumps(declared), encoding="utf-8")
    shutil.copy2(root / "conversion.json", output / "conversion.json")
    return output


def train(dataset, weights, fork, output, *, epochs=50, batch=8, imgsz=640,
          workers=2, seed=42, lr0=0.0001, device=0, smoke=False):
    # These are starting hyperparameters, not previously validated research settings.
    output = Path(output).resolve()
    if output.exists():
        raise FileExistsError(f"Use a new run directory: {output}")
    dataset, weights, fork = map(lambda p: Path(p).resolve(), (dataset, weights, fork))
    if not weights.is_file():
        raise FileNotFoundError(f"Attach author's pretrained .pt as a Kaggle input: {weights}")
    stats = validate_dataset(dataset)
    import torch
    import ultralytics
    from ultralytics import YOLO, settings
    from ultralytics.nn.modules.head import Dist
    from ultralytics.utils import DEFAULT_CFG_DICT
    from ultralytics.utils.loss import v8DistLoss
    if not Path(ultralytics.__file__).resolve().is_relative_to(fork):
        raise RuntimeError(f"Imported wrong ultralytics: {ultralytics.__file__}; restart kernel and bootstrap fork")
    if not {"max_dist", "use_euclidean", "close_dist_sensitive"} <= DEFAULT_CFG_DICT.keys():
        raise RuntimeError("Fork does not support distance training")
    if device != "cpu" and not torch.cuda.is_available():
        raise RuntimeError("Enable GPU in Kaggle notebook settings, or explicitly select device='cpu'")
    settings.update({"sync": False, "wandb": False, "mlflow": False, "comet": False,
                     "clearml": False, "neptune": False, "dvc": False, "raytune": False})
    model = YOLO(str(weights), task="dist")
    if model.task != "dist" or not isinstance(model.model.model[-1], Dist):
        raise ValueError("Checkpoint is not YOLO11-dist; do not substitute standard yolo11n.pt")
    original_names = model.names
    output.mkdir(parents=True)
    import yaml
    data_yaml = output / "phenikaa.yaml"
    data_yaml.write_text(yaml.safe_dump({"path": str(dataset), "train": "images/train", "val": "images/val",
                                         "test": "images/test", "names": NAMES}, sort_keys=False), encoding="utf-8")
    args = dict(data=str(data_yaml), epochs=1 if smoke else epochs, batch=batch, imgsz=imgsz,
                workers=workers, device=device, seed=seed, deterministic=True,
                optimizer="AdamW", lr0=lr0, warmup_bias_lr=0.0, freeze=0,
                patience=15, max_dist=100.0, use_euclidean=False, dist=DEFAULT_CFG_DICT["dist"],
                # Disable image geometry/mixing from the first epoch, preserving metre labels.
                degrees=0.0, translate=0.0, scale=0.0, shear=0.0, perspective=0.0,
                flipud=0.0, fliplr=0.0, mosaic=0.0, mixup=0.0, copy_paste=0.0, cutmix=0.0,
                close_dist_sensitive=0, multi_scale=False,
                # Disable AMP auto-check (it can download another standard YOLO model).
                amp=False, cache=False, plots=True, save=True, save_period=5,
                project=str(output), name="train", exist_ok=False, max_det=300)
    if smoke:
        args["fraction"] = min(1.0, batch * 2 / stats["train:images"])
    def verify_training_head(trainer):
        core = trainer.model.module if hasattr(trainer.model, "module") else trainer.model
        if not isinstance(core.model[-1], Dist) or core.model[-1].nc != 3:
            raise RuntimeError("Training model must keep Dist head with nc=3")
        if not isinstance(core.init_criterion(), v8DistLoss):
            raise RuntimeError("Training must preserve author's distance loss")
    model.add_callback("on_train_start", verify_training_head)
    commit = subprocess.check_output(["git", "-C", str(fork), "rev-parse", "HEAD"], text=True).strip()
    packages = {}
    for name in ("torch", "torchvision", "numpy", "opencv-python", "opencv-python-headless",
                 "opencv-contrib-python", "ultralytics"):
        try:
            packages[name] = importlib.metadata.version(name)
        except importlib.metadata.PackageNotFoundError:
            packages[name] = None
    record = {"args": args, "smoke_only": smoke, "checkpoint": str(weights),
              "checkpoint_sha256": hashlib.sha256(weights.read_bytes()).hexdigest(),
              "original_names": original_names, "target_names": NAMES, "fork_commit": commit,
              "fork_diff": subprocess.check_output(["git", "-C", str(fork), "diff"], text=True),
              "python": sys.version, "packages": packages, "dataset_stats": stats,
              "selection": "author validation fitness when depth exists; no depth match gives zero depth contribution",
              "validation_adapter": "exact one-to-one TP@0.5 depth pairs; guard missing-depth fitness; head/loss unchanged"}
    (output / "experiment.json").write_text(json.dumps(record, indent=2), encoding="utf-8")
    with (output / "pip-freeze.txt").open("w", encoding="utf-8") as stream:
        subprocess.run([sys.executable, "-m", "pip", "freeze"], stdout=stream, check=True)
    trainer_type, _, _ = validation_types()
    model.train(trainer=trainer_type, **args)
    best = Path(model.trainer.best)
    if not best.is_file():
        raise RuntimeError("Training ended without best.pt; inspect training log")
    print(f"Saved checkpoint: {best}")
    return best, data_yaml


def evaluate(weights, data_yaml, output, *, split="test", device=0, imgsz=640, batch=8):
    """Evaluate with exact one-to-one depth pairs and report matching coverage."""
    if split not in {"val", "test"}:
        raise ValueError("Evaluation split must be val or test")
    from ultralytics import YOLO
    output = Path(output)
    output.mkdir(parents=True, exist_ok=True)
    _, validator_type, _ = validation_types()
    metrics = YOLO(str(weights), task="dist").val(validator=validator_type,
        data=str(data_yaml), split=split, device=device, imgsz=imgsz, batch=batch,
        workers=0, max_dist=100.0, use_euclidean=False, conf=0.001, iou=0.7,
        max_det=300, plots=False, project=str(output), name=split)
    # Fork exposes RMSE in its distance matrix; it is absent from results_dict.
    depth = metrics._mean_dist_met[:, 0]
    report = {"split": split, "weights": str(weights), "results": metrics.results_dict,
              "MAE_m": float(depth[0]), "MRE_percent": float(depth[1]) * 100,
              "RMSE_m": float(depth[2]), "counts": metrics.distance_counts,
              "matching": "same-class one-to-one TP@IoU0.5 pairs using pinned fork detection order",
              "note": "MRE in results_dict is a fraction; MRE_percent is converted to percent. "
                      "Missing depth metrics are null; original console may display -1."}
    for key in ("MAE_m", "MRE_percent", "RMSE_m"):
        if report[key] < 0 or not math.isfinite(report[key]):
            report[key] = None
    report["results"] = {key: float(value) if math.isfinite(float(value))
                         and not (key in {"metrics/MAE(D)", "metrics/MRE(D)"} and float(value) < 0) else None
                         for key, value in report["results"].items()}
    counts = report["counts"]
    report["matched_gt_fraction"] = counts["matched_valid_depth"] / counts["gt_objects"] if counts["gt_objects"] else None
    (output / f"{split}_metrics.json").write_text(json.dumps(report, indent=2, allow_nan=False), encoding="utf-8")
    return report
