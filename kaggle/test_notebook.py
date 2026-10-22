"""Verify generated cells preserve helpers and run together as notebook globals."""
import ast
import json
import shutil
import tempfile
import unittest
from pathlib import Path

from test_pipeline import make_fixture

HERE = Path(__file__).resolve().parent


class NotebookTests(unittest.TestCase):
    def setUp(self):
        self.notebook = json.loads((HERE / "phenikaa_yolo11_dist_finetune.ipynb").read_text(encoding="utf-8"))

    def test_twelve_numbered_sections_and_python_cells(self):
        headings = ["".join(cell["source"]) for cell in self.notebook["cells"]
                    if cell["cell_type"] == "markdown"]
        numbered = [source.splitlines()[0] for source in headings if source.startswith("## Phần ")]
        self.assertEqual(len(numbered), 12)
        for index, heading in enumerate(numbered, 1):
            self.assertTrue(heading.startswith(f"## Phần {index} —"), heading)
        for index, cell in enumerate(self.notebook["cells"]):
            if cell["cell_type"] == "code":
                source = "".join(cell["source"])
                ast.parse(source, filename=f"cell_{index}")
                self.assertFalse(cell["outputs"])

    def test_embedded_modules_reassemble_exactly(self):
        for filename in ("resolve_inputs.py", "prepare_phenikaa.py", "train_distance.py"):
            sources = ["".join(cell["source"]) for cell in self.notebook["cells"]
                       if cell["metadata"].get("source_module") == filename]
            self.assertGreaterEqual(len(sources), 2)
            self.assertEqual("".join(sources), (HERE / filename).read_text(encoding="utf-8"))

    def test_helper_cells_execute_in_shared_notebook_namespace(self):
        namespace = {"__name__": "__notebook_test__"}
        for index, cell in enumerate(self.notebook["cells"]):
            if "source_module" in cell["metadata"]:
                exec(compile("".join(cell["source"]), f"cell_{index}", "exec"), namespace)
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            raw, calib = make_fixture(root)
            inputs = root / "input"
            raw_mount = inputs / "datasets/student/phenika/Mini Dataset"
            calib_mount = inputs / "datasets/student/phnika2/Calib Information"
            shutil.copytree(raw, raw_mount)
            shutil.copytree(calib, calib_mount)
            weights = inputs / "models/student/yolo11n-doan/pytorch/yolo11n-doan/1/model.pt"
            weights.parent.mkdir(parents=True)
            weights.write_bytes(b"test placeholder; do not deserialize")
            paths = namespace["resolve_inputs"](inputs)
            self.assertEqual(paths["raw_root"], raw_mount)
            self.assertEqual(paths["calib_root"], calib_mount)
            self.assertEqual(paths["weights"], weights)
            converted = namespace["prepare"](raw_mount, calib_mount, root / "converted",
                                              overlays_per_sequence=0)
            stats = namespace["validate_dataset"](converted)
            self.assertEqual(stats["train:images"], 2)
            self.assertEqual(stats["train:Car"], 2)


if __name__ == "__main__":
    unittest.main()
