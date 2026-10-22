"""Resolve PHENIKAA inputs across legacy and current Kaggle mount layouts.

This module only inspects paths. It never downloads data or loads a checkpoint.
Use explicit overrides whenever multiple matching inputs are attached.
"""
from pathlib import Path


CALIBRATION_FILES = ("Camera_Intrinsics.json", "Sensor_Extrinsics.json")
AUTHOR_CHECKPOINT = "yolo11n-dist_ep200 (1).pt"


def _unique_paths(paths):
    return sorted(set(paths), key=lambda path: path.as_posix())


def _mounted_scopes(input_root, slug, kind):
    """Return matching legacy mounts and /<kind>/<owner>/<slug> mounts."""
    if not slug:
        return []
    scopes = []
    legacy = input_root / slug
    if legacy.is_dir():
        scopes.append(legacy)
    modern = input_root / kind
    if modern.is_dir():
        scopes.extend(path for path in modern.glob(f"*/{slug}") if path.is_dir())
    return _unique_paths(scopes)


def _scopes(input_root, slug, kind):
    # Search by content only when the expected mount is absent. An existing but
    # incomplete mount should not silently select an unrelated attached input.
    return _mounted_scopes(input_root, slug, kind) or [input_root]


def _candidates(scopes, filename, *, directories=False):
    found = []
    for scope in scopes:
        if directories and scope.name == filename:
            found.append(scope)
        for path in scope.rglob(filename):
            if (directories and path.is_dir()) or (not directories and path.is_file()):
                found.append(path)
    return _unique_paths(found)


def _choose(candidates, description, override_name, scopes):
    if not candidates:
        searched = "\n".join(f"  - {path}" for path in scopes)
        raise FileNotFoundError(
            f"No {description} found. Check Kaggle Add Input or set {override_name}. "
            f"Searched:\n{searched}"
        )
    if len(candidates) > 1:
        choices = "\n".join(f"  - {path}" for path in candidates)
        raise ValueError(
            f"Multiple {description} candidates; set {override_name} explicitly:\n{choices}"
        )
    return candidates[0]


def _directory_override(value, name):
    path = Path(value).expanduser()
    if not path.is_dir():
        raise FileNotFoundError(f"{name} must point to an existing directory: {path}")
    return path


def _validate_calibration(path):
    missing = [name for name in CALIBRATION_FILES if not (path / name).is_file()]
    if missing:
        raise FileNotFoundError(f"CALIB_ROOT {path} is missing: {', '.join(missing)}")
    return path


def resolve_inputs(input_root, *, dataset_slug="phenika", calibration_slug="phnika2",
                   model_slug="yolo11n-doan", raw_root=None, calib_root=None, weights=None):
    """Return ``raw_root``, ``calib_root`` and ``weights`` as :class:`Path` values.

    Supports ``/kaggle/input/<slug>`` and current dataset/model mount layouts,
    with any number of wrapper folders inside each input. The raw directory is
    named ``Mini Dataset``; the calibration directory contains both JSON files.
    A missing slug falls back to a unique content match across attached inputs.

    Checkpoints are restricted to the requested model mount when it exists.
    Prefer a unique exact author checkpoint name; otherwise require a single
    .pt file. Ambiguity always raises an error listing candidates. An explicit
    override selects a file/directory directly and must exist.
    """
    input_root = Path(input_root).expanduser()
    if not input_root.is_dir():
        raise FileNotFoundError(f"Kaggle INPUT_ROOT does not exist: {input_root}")

    if raw_root is not None:
        raw = _directory_override(raw_root, "RAW_ROOT")
    else:
        scopes = _scopes(input_root, dataset_slug, "datasets")
        raw = _choose(_candidates(scopes, "Mini Dataset", directories=True),
                      "Mini Dataset directory", "RAW_ROOT", scopes)

    if calib_root is not None:
        calibration = _validate_calibration(_directory_override(calib_root, "CALIB_ROOT"))
    else:
        scopes = _scopes(input_root, calibration_slug, "datasets")
        candidates = _unique_paths(
            path.parent for path in _candidates(scopes, CALIBRATION_FILES[0])
            if (path.parent / CALIBRATION_FILES[1]).is_file()
        )
        calibration = _choose(candidates, "calibration directory containing both "
                              + " and ".join(CALIBRATION_FILES), "CALIB_ROOT", scopes)

    if weights is not None:
        checkpoint = Path(weights).expanduser()
        if not checkpoint.is_file() or checkpoint.suffix.lower() != ".pt":
            raise FileNotFoundError(f"WEIGHTS must point to an existing .pt file: {checkpoint}")
    else:
        scopes = _scopes(input_root, model_slug, "models")
        candidates = _candidates(scopes, "*.pt")
        preferred = [path for path in candidates if path.name == AUTHOR_CHECKPOINT]
        checkpoint = _choose(preferred or candidates, "checkpoint .pt file", "WEIGHTS", scopes)

    return {"raw_root": raw, "calib_root": calibration, "weights": checkpoint}
