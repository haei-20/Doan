"""PHENIKAA devkit TXT -> rectified CAM_P_F images and YOLO-dist labels.

Schema follows official tutorials 04 and 08: x y z l w h yaw class,
geometric box centre, yaw in radians around source Z, source-to-camera Rt.
No LiDAR download is needed. Inspect overlays before accepting the labels.
"""
from __future__ import annotations

import hashlib
import json
import math
import random
from collections import Counter
from pathlib import Path

import cv2
import numpy as np

NAMES = {0: "Car", 1: "Rider", 2: "Pedestrian"}
CLASS_IDS = {name.casefold(): idx for idx, name in NAMES.items()}
EDGES = [(0, 1), (1, 2), (2, 3), (3, 0), (4, 5), (5, 6),
         (6, 7), (7, 4), (0, 4), (1, 5), (2, 6), (3, 7)]


def read_annotations(path):
    objects = []
    for line_no, line in enumerate(Path(path).read_text(encoding="utf-8-sig").splitlines(), 1):
        if not line.strip():
            continue
        parts = line.split()
        if len(parts) < 8:
            raise ValueError(f"{path}:{line_no}: expected x y z l w h yaw class")
        values = np.asarray([float(v) for v in parts[:7]], dtype=np.float64)
        if not np.isfinite(values).all() or np.any(values[3:6] <= 0):
            raise ValueError(f"{path}:{line_no}: nonfinite coordinates or nonpositive dimensions")
        objects.append((values, " ".join(parts[7:]).casefold()))
    return objects


def box_corners(values):
    x, y, z, length, width, height, yaw = values
    corners = np.asarray([[-1, -1, -1], [1, -1, -1], [1, 1, -1], [-1, 1, -1],
                          [-1, -1, 1], [1, -1, 1], [1, 1, 1], [-1, 1, 1]], dtype=float)
    corners *= np.asarray([length, width, height]) / 2
    c, s = math.cos(yaw), math.sin(yaw)
    rotation = np.asarray([[c, -s, 0], [s, c, 0], [0, 0, 1]])
    return corners @ rotation.T + [x, y, z]


def transform(points, rt):
    return np.asarray(points) @ rt[:, :3].T + rt[:, 3]


def clip_near(corners, near=0.1):
    """Retain positive-Z vertices and intersections of all 12 box edges."""
    points = [p for p in corners if p[2] >= near]
    for a, b in EDGES:
        p, q = corners[a], corners[b]
        if (p[2] < near) != (q[2] < near):
            points.append(p + (near - p[2]) / (q[2] - p[2]) * (q - p))
    return np.asarray(points, dtype=float).reshape(-1, 3)


def projected_label(values, class_id, rt, intrinsic, width, height,
                    max_dist=100.0, min_visible=0.1, min_pixels=2.0):
    centre = transform(values[:3][None], rt)[0]
    if not 0 < centre[2] <= max_dist:
        return None, "depth"
    points = clip_near(transform(box_corners(values), rt))
    if not len(points):
        return None, "behind"
    homogeneous = points @ intrinsic.T
    uv = homogeneous[:, :2] / homogeneous[:, 2:3]
    if not np.isfinite(uv).all():
        return None, "nonfinite_projection"
    lower, upper = uv.min(axis=0), uv.max(axis=0)
    size = upper - lower
    if np.any(size <= 0):
        return None, "degenerate"
    clipped_lower = np.maximum(lower, [0, 0])
    clipped_upper = np.minimum(upper, [width, height])
    clipped_size = clipped_upper - clipped_lower
    if np.any(clipped_size < min_pixels):
        return None, "outside_or_small"
    # This is image truncation, NOT an estimate of visibility behind other objects.
    if np.prod(clipped_size) / np.prod(size) < min_visible:
        return None, "truncated"
    xy = (clipped_lower + clipped_upper) / 2 / [width, height]
    wh = clipped_size / [width, height]
    return [class_id, *xy, *wh, *centre], None


def assign_splits(sequence_ids, seed=42, ratios=(0.8, 0.1, 0.1), split_file=None):
    ids = sorted(sequence_ids)
    if split_file:
        result = json.loads(Path(split_file).read_text(encoding="utf-8-sig"))
        if set(result) != {"train", "val", "test"}:
            raise ValueError("Split JSON must have train, val, test lists of relative sequence paths")
        flattened = [seq for split in result.values() for seq in split]
        if len(flattened) != len(set(flattened)) or set(flattened) != set(ids):
            raise ValueError("Split sequences must be disjoint and cover exactly the discovered sequences")
    else:
        if len(ids) < 3:
            raise ValueError("Need >=3 sequences for train/val/test. Never split frames from one sequence.")
        if len(ratios) != 3 or min(ratios) <= 0 or not math.isclose(sum(ratios), 1.0):
            raise ValueError("Three positive split ratios must sum to 1")
        random.Random(seed).shuffle(ids)
        n_test = max(1, round(len(ids) * ratios[2]))
        n_val = max(1, round(len(ids) * ratios[1]))
        n_train = len(ids) - n_val - n_test
        if n_train < 1:
            raise ValueError("Split ratios leave no training sequence")
        result = {"train": ids[:n_train], "val": ids[n_train:n_train+n_val], "test": ids[n_train+n_val:]}
    if any(not seqs for seqs in result.values()):
        raise ValueError("Each split needs at least one sequence")
    return result


def prepare(raw_root, calib_root, output, *, seed=42, ratios=(0.8, 0.1, 0.1),
            split_file=None, max_width=1280, frame_stride=1,
            max_frames_per_sequence=None, overlays_per_sequence=2, alpha=0.5,
            min_visible=0.1, min_pixels=2.0):
    raw_root, calib_root, output = map(Path, (raw_root, calib_root, output))
    if output.exists() and any(output.iterdir()):
        raise FileExistsError(f"Output must be empty to avoid stale labels: {output}")
    if frame_stride < 1 or max_width < 1 or not 0 <= alpha <= 1:
        raise ValueError("Invalid frame_stride/max_width/alpha")
    if max_frames_per_sequence is not None and max_frames_per_sequence < 1:
        raise ValueError("max_frames_per_sequence must be positive or None")
    if not 0 <= min_visible <= 1 or min_pixels <= 0:
        raise ValueError("Invalid bbox filtering settings")
    intr_path = calib_root / "Camera_Intrinsics.json"
    extr_path = calib_root / "Sensor_Extrinsics.json"
    camera = json.loads(intr_path.read_text(encoding="utf-8-sig"))["CAM_P_F"]
    extr = json.loads(extr_path.read_text(encoding="utf-8-sig"))["CAM_P_F"]
    rt = np.asarray(extr, dtype=float)
    if rt.shape not in {(3, 4), (4, 4)} or not np.isfinite(rt).all():
        raise ValueError("CAM_P_F extrinsic must be a finite 3x4/4x4 source-to-camera matrix")
    rt = rt[:3]
    if not np.allclose(rt[:, :3] @ rt[:, :3].T, np.eye(3), atol=2e-3):
        raise ValueError("Extrinsic rotation is not orthogonal")
    k = np.asarray(camera["camera_matrix"], dtype=float).reshape(3, 3)
    distortion = np.asarray(camera["distortion_coefficients"], dtype=float)
    if "fisheye" in camera.get("camera_model", "").lower() or len(distortion) not in (4, 5, 8, 12, 14):
        raise ValueError("This converter supports pinhole CAM_P_F only")
    width, height = int(camera["image_width"]), int(camera["image_height"])
    new_k, _ = cv2.getOptimalNewCameraMatrix(k, distortion, (width, height), alpha)
    map1, map2 = cv2.initUndistortRectifyMap(k, distortion, np.eye(3), new_k,
                                          (width, height), cv2.CV_16SC2)
    camera_dirs = sorted(p for p in raw_root.rglob("CAM_P_F") if p.is_dir() and p.parent.name == "camera")
    if not camera_dirs:
        raise FileNotFoundError(f"No <sequence>/camera/CAM_P_F under {raw_root}. Extract archives first.")
    sequences, excluded_sequences = {}, {}
    for camera_dir in camera_dirs:
        seq = camera_dir.parent.parent
        seq_id = seq.relative_to(raw_root).as_posix()
        image_stems = {p.stem for p in camera_dir.iterdir()
                       if p.is_file() and p.suffix.lower() in {".jpg", ".jpeg", ".png"}}
        label_stems = {p.stem for p in (seq / "label").glob("*.txt") if p.is_file()}
        if image_stems & label_stems:
            sequences[seq_id] = seq
        else:
            excluded_sequences[seq_id] = "no exact CAM_P_F image/annotation pairs"
    # Mini Dataset downloads may contain empty camera folders. Exclude explicitly
    # BEFORE splitting, retaining a record rather than creating an empty split.
    for seq in raw_root.iterdir():
        if seq.is_dir() and (seq / "label").is_dir() and not (seq / "camera" / "CAM_P_F").is_dir():
            excluded_sequences[seq.relative_to(raw_root).as_posix()] = "missing CAM_P_F folder"
    if excluded_sequences:
        print("Excluded incomplete sequences:", json.dumps(excluded_sequences, indent=2))
    splits = assign_splits(sequences, seed, ratios, split_file)
    output.mkdir(parents=True, exist_ok=True)
    (output / "split_sequences.json").write_text(json.dumps(splits, indent=2), encoding="utf-8")
    stats, manifest = Counter(), []
    for split, sequence_ids in splits.items():
        for folder in ("images", "labels"):
            (output / folder / split).mkdir(parents=True, exist_ok=True)
        for seq_id in sequence_ids:
            seq = sequences[seq_id]
            # Hash the full relative path; sequence basenames can repeat in different drives.
            prefix = hashlib.sha256(seq_id.encode()).hexdigest()[:16]
            camera_images = sorted(p for p in (seq / "camera" / "CAM_P_F").iterdir()
                                   if p.is_file() and p.suffix.lower() in {".jpg", ".jpeg", ".png"})
            label_dir = seq / "label"
            if not label_dir.is_dir():
                raise FileNotFoundError(f"Missing 3D annotation folder: {label_dir}")
            annotated_stems = {p.stem for p in label_dir.glob("*.txt") if p.is_file()}
            image_stems = {p.stem for p in camera_images}
            stats[f"{split}:unannotated_camera_frames"] += sum(p.stem not in annotated_stems for p in camera_images)
            stats[f"{split}:annotations_without_camera_frame"] += len(annotated_stems - image_stems)
            images = [p for p in camera_images if p.stem in annotated_stems][::frame_stride]
            if max_frames_per_sequence is not None:
                images = images[:max_frames_per_sequence]
            if not images:
                raise ValueError(f"No exact timestamp image/annotation pairs in {seq}")
            if len({p.stem for p in images}) != len(images):
                raise ValueError(f"Duplicate frame stems in {seq}")
            for frame_index, image_path in enumerate(images):
                annotation = seq / "label" / f"{image_path.stem}.txt"
                if not annotation.is_file():
                    raise FileNotFoundError(f"Missing annotation, cannot assume background: {annotation}")
                image = cv2.imread(str(image_path))
                if image is None or image.shape[:2] != (height, width):
                    raise ValueError(f"Image/calibration dimensions mismatch: {image_path}")
                rows = []
                for values, name in read_annotations(annotation):
                    if name not in CLASS_IDS:
                        stats[f"excluded_class:{name}"] += 1
                        continue
                    row, reason = projected_label(values, CLASS_IDS[name], rt, new_k, width, height,
                                                  min_visible=min_visible, min_pixels=min_pixels)
                    if row is None:
                        stats[f"filtered:{reason}"] += 1
                    else:
                        rows.append(row)
                        stats[f"{split}:{NAMES[row[0]]}"] += 1
                image = cv2.remap(image, map1, map2, cv2.INTER_LINEAR)
                if width > max_width:
                    image = cv2.resize(image, (max_width, round(height * max_width / width)),
                                       interpolation=cv2.INTER_AREA)
                stem = f"{prefix}__{image_path.stem}"
                relative_image = f"images/{split}/{stem}.jpg"
                if not cv2.imwrite(str(output / relative_image), image, [cv2.IMWRITE_JPEG_QUALITY, 95]):
                    raise OSError(f"Could not write image: {relative_image}")
                text = "\n".join(str(row[0]) + " " + " ".join(f"{v:.9f}" for v in row[1:]) for row in rows)
                (output / "labels" / split / f"{stem}.txt").write_text(text + ("\n" if text else ""), encoding="utf-8")
                manifest.append({"split": split, "sequence": seq_id, "frame": image_path.stem,
                                 "image": relative_image, "objects": len(rows)})
                stats[f"{split}:images"] += 1
                if not rows:
                    stats[f"{split}:background_images"] += 1
                if frame_index < overlays_per_sequence:
                    overlay = image.copy()
                    oh, ow = overlay.shape[:2]
                    for cls, xc, yc, bw, bh, dx, dy, dz in rows:
                        p1 = (int((xc-bw/2)*ow), int((yc-bh/2)*oh))
                        p2 = (int((xc+bw/2)*ow), int((yc+bh/2)*oh))
                        cv2.rectangle(overlay, p1, p2, (0, 255, 0), 2)
                        cv2.putText(overlay, f"{NAMES[cls]} Z={dz:.1f}m", (p1[0], max(15, p1[1])),
                                    cv2.FONT_HERSHEY_SIMPLEX, .55, (0, 255, 0), 2)
                    (output / "overlays").mkdir(exist_ok=True)
                    if not cv2.imwrite(str(output / "overlays" / f"{stem}.jpg"), overlay):
                        raise OSError("Failed to write overlay")
            print(f"{split}: {seq_id}: {len(images)} frames")
    (output / "manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    metadata = {"camera": "CAM_P_F", "names": NAMES, "distance": "Z_camera_metres",
                "box_reference": "geometric_center_per_devkit_tutorial_08", "rectified": True,
                "projection_K_native": new_k.tolist(), "native_size": [width, height],
                "seed": seed, "ratios": ratios, "frame_stride": frame_stride,
                "max_frames_per_sequence": max_frames_per_sequence, "max_width": max_width,
                "alpha": alpha, "min_visible": min_visible, "min_pixels_native": min_pixels,
                "excluded_sequences": excluded_sequences,
                "near_plane_m": 0.1, "max_dist": 100.0, "stats": dict(stats),
                "calibration_sha256": {p.name: hashlib.sha256(p.read_bytes()).hexdigest()
                                       for p in (intr_path, extr_path)}}
    (output / "conversion.json").write_text(json.dumps(metadata, indent=2), encoding="utf-8")
    print(json.dumps(dict(stats), indent=2))
    return output
