"""Small synthetic checks for geometry, sequence splits, and label validation."""
import json
import tempfile
import unittest
from pathlib import Path

import cv2
import numpy as np

from prepare_phenikaa import assign_splits, box_corners, clip_near, prepare, projected_label
from train_distance import matching_pairs, validate_dataset


def make_fixture(root):
    raw, calib = root / "raw", root / "calib"
    calib.mkdir()
    camera = {"image_width": 64, "image_height": 64, "camera_model": "pinhole",
              "camera_matrix": [[60, 0, 32], [0, 60, 32], [0, 0, 1]],
              "distortion_coefficients": [0, 0, 0, 0, 0]}
    (calib / "Camera_Intrinsics.json").write_text(json.dumps({"CAM_P_F": camera}))
    (calib / "Sensor_Extrinsics.json").write_text(json.dumps({"CAM_P_F": np.eye(4).tolist()}))
    for index in range(3):
        seq = raw / f"seq{index}"
        images = seq / "camera" / "CAM_P_F"
        images.mkdir(parents=True)
        (seq / "label").mkdir()
        for frame in range(2):
            pixels = np.full((64, 64, 3), 100 + 20 * index, np.uint8)
            cv2.rectangle(pixels, (23, 23), (42, 42), (255, 100, 0), -1)
            cv2.imwrite(str(images / f"{frame}.jpg"), pixels)
            (seq / "label" / f"{frame}.txt").write_text(
                "0 0 20 4 2 2 0 Car\n-3 0 15 1 1 2 0 Rider\n3 0 15 1 1 2 0 Pedestrian\n")
    return raw, calib


class PipelineTests(unittest.TestCase):
    def test_distance_matching_uses_unique_gt_and_prediction(self):
        iou = np.asarray([[.9, .9], [.9, .1]])
        pairs = matching_pairs(iou, [0, 0], [0, 0])
        self.assertEqual(len(set(pairs[:, 0])), len(pairs))
        self.assertEqual(len(set(pairs[:, 1])), len(pairs))
        self.assertEqual(len(matching_pairs(iou, [0, 0], [1, 1])), 0)

    def test_projection_known_geometry(self):
        values = np.asarray([0, 0, 10, 4, 2, 2, 0.0])
        k = np.asarray([[100, 0, 50], [0, 100, 50], [0, 0, 1]])
        row, reason = projected_label(values, 0, np.eye(4)[:3], k, 100, 100)
        self.assertIsNone(reason)
        np.testing.assert_allclose(row[1:5], [.5, .5, 4/9, 2/9])
        np.testing.assert_allclose(row[5:], [0, 0, 10])

    def test_near_plane_and_behind_camera(self):
        corners = box_corners(np.asarray([0, 0, .4, 2, 2, 2, 0]))
        clipped = clip_near(corners)
        self.assertTrue(np.all(clipped[:, 2] >= .1 - 1e-12))
        self.assertTrue(np.any(np.isclose(clipped[:, 2], .1)))
        row, reason = projected_label(np.asarray([0, 0, -10, 2, 2, 2, 0]),
                                      0, np.eye(4)[:3], np.eye(3), 100, 100)
        self.assertIsNone(row)
        self.assertEqual(reason, "depth")

    def test_sequence_splits(self):
        first = assign_splits(["a", "b", "c", "d"], seed=42)
        self.assertEqual(first, assign_splits(["d", "c", "b", "a"], seed=42))
        self.assertFalse(set(first["train"]) & set(first["test"]))
        with self.assertRaises(ValueError):
            assign_splits(["a"])

    def test_raw_to_labels_and_reject_corruption(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            raw, calib = make_fixture(root)
            output = prepare(raw, calib, root / "converted", overlays_per_sequence=1)
            stats = validate_dataset(output)
            self.assertEqual(stats["train:images"], 2)
            self.assertEqual(stats["train:Car"], 2)
            self.assertEqual(len(list((output / "overlays").glob("*.jpg"))), 3)
            labels = list((output / "labels" / "train").glob("*.txt"))
            lines = labels[0].read_text().splitlines()
            lines[0] = "0 .5 .5 .2 .2 1 2"
            labels[0].write_text("\n".join(lines))
            with self.assertRaisesRegex(ValueError, "8 columns"):
                validate_dataset(output)

    def test_reject_sequence_leakage(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            raw, calib = make_fixture(root)
            output = prepare(raw, calib, root / "converted", overlays_per_sequence=0)
            path = output / "split_sequences.json"
            splits = json.loads(path.read_text())
            splits["val"] = splits["train"]
            path.write_text(json.dumps(splits))
            with self.assertRaisesRegex(ValueError, "leakage"):
                validate_dataset(output)

    def test_unannotated_images_are_not_background(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            raw, calib = make_fixture(root)
            camera = raw / "seq0" / "camera" / "CAM_P_F"
            cv2.imwrite(str(camera / "unannotated.jpg"), np.zeros((64, 64, 3), np.uint8))
            (raw / "empty_sequence" / "camera" / "CAM_P_F").mkdir(parents=True)
            (raw / "empty_sequence" / "label").mkdir()
            output = prepare(raw, calib, root / "converted", overlays_per_sequence=0)
            stats = validate_dataset(output)
            self.assertEqual(sum(stats[f"{s}:images"] for s in ("train", "val", "test")), 6)
            metadata = json.loads((output / "conversion.json").read_text())
            self.assertIn("empty_sequence", metadata["excluded_sequences"])
            self.assertEqual(sum(value for key, value in metadata["stats"].items()
                                 if key.endswith(":unannotated_camera_frames")), 1)


if __name__ == "__main__":
    unittest.main()
