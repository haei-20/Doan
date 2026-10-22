"""Checks for Kaggle input resolution; no model packages or downloads required."""
import tempfile
import unittest
from pathlib import Path

from resolve_inputs import AUTHOR_CHECKPOINT, CALIBRATION_FILES, resolve_inputs


class InputTests(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name) / "input"
        self.root.mkdir()

    def directory(self, relative):
        path = self.root / relative
        path.mkdir(parents=True, exist_ok=True)
        return path

    def checkpoint(self, relative):
        path = self.root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(b"placeholder; resolver must not load this file")
        return path

    def calibration(self, relative):
        path = self.directory(relative)
        for name in CALIBRATION_FILES:
            (path / name).write_text("{}", encoding="utf-8")
        return path

    def legacy_inputs(self):
        raw = self.directory("phenika/Mini Dataset")
        calib = self.calibration("phnika2/Calib Information")
        weights = self.checkpoint("yolo11n-doan/pytorch/default/1/" + AUTHOR_CHECKPOINT)
        return {"raw_root": raw, "calib_root": calib, "weights": weights}

    def test_current_kaggle_mounts_and_nested_folders(self):
        expected = {
            "raw_root": self.directory("datasets/student/phenika/download/Mini Dataset"),
            "calib_root": self.calibration("datasets/student/phnika2/wrapper/Calib Information"),
            "weights": self.checkpoint("models/student/yolo11n-doan/pytorch/yolo11n-doan/1/"
                                       + AUTHOR_CHECKPOINT),
        }
        self.assertEqual(resolve_inputs(self.root), expected)

    def test_legacy_kaggle_mounts(self):
        expected = self.legacy_inputs()
        self.assertEqual(resolve_inputs(self.root), expected)

    def test_unknown_slug_falls_back_to_unique_content(self):
        expected = {
            "raw_root": self.directory("datasets/user/renamed-data/Mini Dataset"),
            "calib_root": self.calibration("datasets/user/phenika2/Calib Information"),
            "weights": self.checkpoint("models/user/renamed-model/pytorch/default/1/renamed.pt"),
        }
        self.assertEqual(resolve_inputs(self.root), expected)

    def test_matching_slug_ignores_other_inputs(self):
        expected = self.legacy_inputs()
        self.directory("unrelated/Mini Dataset")
        self.calibration("unrelated/Calib Information")
        self.checkpoint("unrelated/best.pt")
        self.assertEqual(resolve_inputs(self.root), expected)

    def test_author_checkpoint_has_priority_in_selected_mount(self):
        expected = self.legacy_inputs()
        self.checkpoint("yolo11n-doan/pytorch/default/1/best.pt")
        self.checkpoint("yolo11n-doan/pytorch/default/1/last.pt")
        self.assertEqual(resolve_inputs(self.root), expected)

    def test_single_renamed_checkpoint(self):
        expected = self.legacy_inputs()
        expected["weights"].unlink()
        expected["weights"] = self.checkpoint("yolo11n-doan/pytorch/default/1/export.pt")
        self.assertEqual(resolve_inputs(self.root), expected)

    def test_duplicate_author_checkpoints_require_override(self):
        expected = self.legacy_inputs()
        duplicate = self.checkpoint("yolo11n-doan/pytorch/default/2/" + AUTHOR_CHECKPOINT)
        with self.assertRaisesRegex(ValueError, "WEIGHTS") as caught:
            resolve_inputs(self.root)
        self.assertIn(str(expected["weights"]), str(caught.exception))
        self.assertIn(str(duplicate), str(caught.exception))
        self.assertEqual(resolve_inputs(self.root, weights=duplicate)["weights"], duplicate)

    def test_best_and_last_are_not_chosen_arbitrarily(self):
        expected = self.legacy_inputs()
        expected["weights"].unlink()
        self.checkpoint("yolo11n-doan/best.pt")
        self.checkpoint("yolo11n-doan/last.pt")
        with self.assertRaisesRegex(ValueError, "WEIGHTS"):
            resolve_inputs(self.root)

    def test_duplicate_raw_directories_require_override(self):
        expected = self.legacy_inputs()
        self.directory("phenika/second/Mini Dataset")
        with self.assertRaisesRegex(ValueError, "RAW_ROOT"):
            resolve_inputs(self.root)
        self.assertEqual(resolve_inputs(self.root, raw_root=expected["raw_root"]), expected)

    def test_duplicate_calibration_requires_override(self):
        expected = self.legacy_inputs()
        self.calibration("phnika2/second/Calib Information")
        with self.assertRaisesRegex(ValueError, "CALIB_ROOT"):
            resolve_inputs(self.root)
        self.assertEqual(resolve_inputs(self.root, calib_root=expected["calib_root"]), expected)

    def test_fallback_content_must_be_unique(self):
        self.legacy_inputs()
        self.directory("other/Mini Dataset")
        with self.assertRaisesRegex(ValueError, "RAW_ROOT"):
            resolve_inputs(self.root, dataset_slug="unknown")

    def test_explicit_overrides_allow_custom_names(self):
        self.legacy_inputs()
        expected = {
            "raw_root": self.directory("custom/raw"),
            "calib_root": self.calibration("custom/calibration"),
            "weights": self.checkpoint("custom/my-checkpoint.pt"),
        }
        self.assertEqual(resolve_inputs(self.root, **expected), expected)

    def test_overrides_must_exist(self):
        expected = self.legacy_inputs()
        for key, name in (("raw_root", "RAW_ROOT"), ("calib_root", "CALIB_ROOT"),
                          ("weights", "WEIGHTS")):
            with self.subTest(key=key):
                with self.assertRaisesRegex(FileNotFoundError, name):
                    resolve_inputs(self.root, **{key: self.root / "missing"})
        invalid = self.checkpoint("custom/not-a-checkpoint.txt")
        with self.assertRaisesRegex(FileNotFoundError, "WEIGHTS"):
            resolve_inputs(self.root, weights=invalid)

    def test_calibration_requires_both_files_in_same_directory(self):
        expected = self.legacy_inputs()
        (expected["calib_root"] / CALIBRATION_FILES[1]).unlink()
        self.directory("phnika2/elsewhere")
        (self.root / "phnika2/elsewhere" / CALIBRATION_FILES[1]).write_text("{}")
        with self.assertRaisesRegex(FileNotFoundError, "Sensor_Extrinsics.json"):
            resolve_inputs(self.root)
        with self.assertRaisesRegex(FileNotFoundError, "Sensor_Extrinsics.json"):
            resolve_inputs(self.root, calib_root=expected["calib_root"])

    def test_existing_incomplete_mount_does_not_select_unrelated_checkpoint(self):
        expected = self.legacy_inputs()
        expected["weights"].unlink()
        self.checkpoint("unrelated/best.pt")
        with self.assertRaisesRegex(FileNotFoundError, "WEIGHTS"):
            resolve_inputs(self.root)

    def test_missing_input_root(self):
        with self.assertRaisesRegex(FileNotFoundError, "INPUT_ROOT"):
            resolve_inputs(self.root / "missing")


if __name__ == "__main__":
    unittest.main()
