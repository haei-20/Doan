"""Build a standalone Kaggle notebook with normal Python cells grouped by task."""
import ast
import json
import textwrap
from pathlib import Path

HERE = Path(__file__).resolve().parent
cells = []


def markdown(source):
    cells.append({"cell_type": "markdown", "metadata": {},
                  "source": textwrap.dedent(source).strip().splitlines(True)})


def code(source, metadata=None, *, literal=False):
    source = source if literal else textwrap.dedent(source).strip() + "\n"
    cells.append({"cell_type": "code", "metadata": metadata or {}, "execution_count": None,
                  "outputs": [], "source": source.splitlines(True)})


def module_cells(filename, groups):
    """Embed full source in order, cutting only BEFORE complete top-level functions.

    groups: (start_function_or_None, heading, explanation) in source order.
    Source metadata lets tests reconstruct each module byte for byte.
    """
    source = (HERE / filename).read_text(encoding="utf-8")
    lines = source.splitlines(True)
    nodes = {node.name: node for node in ast.parse(source).body
             if isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef, ast.ClassDef))}
    starts = [0 if name is None else nodes[name].lineno - 1 for name, _, _ in groups]
    if starts != sorted(set(starts)) or starts[0] != 0:
        raise ValueError(f"Invalid module section boundaries: {filename}")
    for index, (_, heading, explanation) in enumerate(groups):
        start, end = starts[index], starts[index + 1] if index + 1 < len(starts) else len(lines)
        markdown(f"### {heading}\n\n{explanation}")
        code("".join(lines[start:end]), {"source_module": filename,
             "source_start_line": start + 1, "source_end_line": end}, literal=True)


markdown("""
    # Fine-tune YOLO11-dist trên PHENIKAA — Kaggle

    Notebook gồm **34 ô code nhỏ**, đánh số **01 → 34**, trong **12 phần** bên dưới.
    Chạy từng ô từ trên xuống; ô định nghĩa hàm cũng cần chạy trước ô gọi hàm.
    Mỗi bước có code riêng; các hàm chuẩn bị dữ liệu,
    huấn luyện và đánh giá được chia thành cell Python có thể đọc và chạy trực tiếp.
    Không cần upload thêm file helper.

    Input theo ảnh của bạn:

    | Nguồn trong Kaggle | Nội dung |
    | --- | --- |
    | Dataset `phenika` | `Mini Dataset/<sequence>/camera/CAM_P_F` và `label` |
    | Dataset `phnika2` | `Calib Information/Camera_Intrinsics.json`, `Sensor_Extrinsics.json` |
    | Models `yolo11n-doan` | Checkpoint `.pt` của YOLO11-dist |

    Notebook tự xác định đường dẫn thật bên dưới `/kaggle/input`, kể cả mount có owner,
    framework và version. Tên mục Models không nhất thiết trùng tên file checkpoint.
    Bật **GPU và Internet** trước khi chạy. Không cần LiDAR cho bước chuyển nhãn.

    Chia tập theo sequence, học ba lớp `Car=0`, `Rider=1`, `Pedestrian=2`,
    `dz=Z_camera` theo mét trong `(0,100]`. Cần ít nhất ba sequence có cặp ảnh–nhãn.
    Converter dùng schema devkit TXT `x y z l w h yaw class`: tâm hình học, yaw radian
    quanh Z nguồn, extrinsic source→camera. Hyperparameter là cấu hình khởi đầu.
""")
markdown("""
    ## Phần 1 — Cấu hình input và huấn luyện

    Tên ba nguồn đã điền theo ảnh. Để ba đường dẫn override là `None` để tự tìm;
    chỉ điền `Path(...)` nếu có nhiều bản trùng nhau. Đường dẫn ổ `D:` chỉ tồn tại trên máy local.

    ### 1.1. Tên input trên Kaggle
""")
code('''
    from pathlib import Path
    import os, sys, subprocess, json, shutil, uuid, importlib.util

    INPUT_ROOT = Path("/kaggle/input")
    DATASET_SLUG = "phenika"
    CALIBRATION_SLUG = "phnika2"
    MODEL_SLUG = "yolo11n-doan"

    # Override tùy chọn; ví dụ Path("/kaggle/input/phenika/Mini Dataset").
    RAW_ROOT_OVERRIDE = None
    CALIB_ROOT_OVERRIDE = None
    WEIGHTS_OVERRIDE = None
    print("Input:", INPUT_ROOT, DATASET_SLUG, CALIBRATION_SLUG, MODEL_SLUG)
''')
markdown("""
    ### 1.2. Tham số chuyển dữ liệu

    Seed, tỷ lệ chia tập và số frame lấy từ mỗi sequence. Đặt `MAX_FRAMES_PER_SEQUENCE = 30`
    nếu chỉ muốn thử nhanh.
""")
code('''
    SEED = 42
    SPLIT_FILE = None
    SPLIT_RATIOS = (0.8, 0.1, 0.1)
    FRAME_STRIDE = 1
    MAX_FRAMES_PER_SEQUENCE = None  # Đặt 30 để thử chuyển đổi nhanh.
    MAX_WIDTH = 1280
''')
markdown("""
    ### 1.3. Tham số huấn luyện

    Số epoch, batch, kích thước ảnh, learning rate và GPU. Thiếu VRAM thì giảm `BATCH`.
""")
code('''
    EPOCHS, BATCH, IMGSZ, WORKERS = 50, 8, 640, 2
    LR0 = 1e-4
    DEVICE = 0  # Một GPU; giảm BATCH xuống 4 hoặc 2 nếu thiếu VRAM.
    RUN_FULL_TRAIN = True
    RUN_TEST = False  # Chỉ bật sau khi chốt checkpoint bằng validation.
''')
markdown("""
    ### 1.4. Thư mục làm việc và mã lần chạy

    Mỗi lần chạy ô này sinh `RUN_ID` mới nên thư mục output không bị trùng.
""")
code('''
    WORK = Path("/kaggle/working")
    WORK.mkdir(parents=True, exist_ok=True)
    FORK = WORK / "yolo11-distance-estimation"
    FORK_COMMIT = "e206b0db5fb2df49a0c3d35b6d0fbdc6afd93305"
    RUN_ID = uuid.uuid4().hex[:8]
    DATASET = WORK / f"phenikaa_dist_{RUN_ID}"
    RUN_DIR = WORK / f"phenikaa_run_{RUN_ID}"
    os.environ.update(YOLO_CONFIG_DIR=str(WORK / "yolo_config"), WANDB_MODE="disabled",
                      COMET_MODE="DISABLED", MPLBACKEND="Agg", YOLO_AUTOINSTALL="false")
    print("Run:", RUN_ID, "Outputs:", RUN_DIR)
''')
markdown("""
    ## Phần 2 — Xác định và kiểm tra đường dẫn thật

    Bước này chỉ đọc danh sách file. Nếu có nhiều checkpoint hoặc calibration, notebook
    sẽ in các lựa chọn để bạn điền override; không tự chọn một file `best.pt` bất kỳ.
""")
module_cells("resolve_inputs.py", [
    (None, "2.1. Hàm tìm thư mục mount", "Liệt kê các thư mục Kaggle đã mount cho mỗi input."),
    ("_candidates", "2.2. Hàm liệt kê và chọn ứng viên", "Tìm file/thư mục khớp tên; báo lỗi nếu thiếu hoặc có nhiều bản."),
    ("_directory_override", "2.3. Hàm kiểm tra override và calibration", "Kiểm tra đường dẫn bạn tự điền và hai file calibration."),
    ("resolve_inputs", "2.4. Hàm xác định ba đường dẫn", "Ghép các hàm trên để trả về dữ liệu, calibration và checkpoint.")])
markdown("""
    ### 2.5. Chạy tìm đường dẫn
""")
code('''
    paths = resolve_inputs(INPUT_ROOT, dataset_slug=DATASET_SLUG,
                          calibration_slug=CALIBRATION_SLUG, model_slug=MODEL_SLUG,
                          raw_root=RAW_ROOT_OVERRIDE, calib_root=CALIB_ROOT_OVERRIDE,
                          weights=WEIGHTS_OVERRIDE)
    RAW_ROOT, CALIB_ROOT, WEIGHTS = paths["raw_root"], paths["calib_root"], paths["weights"]
    for name, path in paths.items():
        print(f"{name}: {path}")
''')
markdown("""
    ## Phần 3 — Cài fork YOLO11-dist

    Giữ PyTorch/CUDA, NumPy và OpenCV của Kaggle. Cài fork với `--no-deps` và bổ sung
    dependency còn thiếu. Nếu đã import Ultralytics trước đó, restart session và chạy từ đầu.

    ### 3.1. Tải fork đúng commit
""")
code('''
    if any(name == "ultralytics" or name.startswith("ultralytics.") for name in sys.modules):
        raise RuntimeError("Restart session rồi chạy từ Phần 1 để tránh module Ultralytics cũ.")
    if not FORK.exists():
        subprocess.run(["git", "clone", "https://github.com/daflh/yolo11-distance-estimation.git", str(FORK)], check=True)
    subprocess.run(["git", "-C", str(FORK), "checkout", "--detach", FORK_COMMIT], check=True)
    print("Fork commit:", FORK_COMMIT)
''')
markdown("""
    ### 3.2. Cài fork và thư viện còn thiếu

    Cài fork ở chế độ `-e --no-deps` để giữ PyTorch của Kaggle.
""")
code('''
    subprocess.run([sys.executable, "-m", "pip", "install", "--no-deps", "-e", str(FORK)], check=True)
    optional = {"polars": "polars", "thop": "ultralytics-thop>=2.0.0", "torchinfo": "torchinfo>=1.8.0"}
    missing = [package for module, package in optional.items() if importlib.util.find_spec(module) is None]
    if missing:
        subprocess.run([sys.executable, "-m", "pip", "install", *missing], check=True)
    print("Đã cài thêm:", missing or "không cần")
''')
markdown("""
    ### 3.3. Import và kiểm tra GPU

    Phải import đúng Ultralytics trong thư mục fork; nếu báo sai thì restart session.
""")
code('''
    sys.path.insert(0, str(FORK))

    import torch, cv2, numpy as np, yaml, ultralytics
    if not Path(ultralytics.__file__).resolve().is_relative_to(FORK.resolve()):
        raise RuntimeError(f"Đang import sai fork: {ultralytics.__file__}")
    if DEVICE != "cpu" and not torch.cuda.is_available():
        raise RuntimeError("Bật GPU trong Kaggle settings trước khi train.")
    print("Fork:", ultralytics.__file__)
    print("Torch:", torch.__version__)
    print("Device:", torch.cuda.get_device_name(DEVICE) if DEVICE != "cpu" else "CPU")
''')
markdown("""
    ## Phần 4 — Kiểm tra checkpoint và calibration

    File `.pt` trong Models có thể được đổi tên. Kiểm tra thực tế phải còn task `dist`
    và head `Dist`. Checkpoint KITTI gốc dự kiến có bảy lớp; ba lớp sẽ được cấu hình
    khi fine-tune. Chỉ mở checkpoint từ nguồn bạn tin cậy.

    ### 4.1. Kiểm tra checkpoint YOLO11-dist
""")
code('''
    from ultralytics import YOLO, settings
    from ultralytics.nn.modules.head import Dist
    settings.update({"sync": False, "wandb": False, "mlflow": False, "comet": False,
                     "clearml": False, "neptune": False, "dvc": False, "raytune": False})
    checkpoint = YOLO(str(WEIGHTS), task="dist")
    if checkpoint.task != "dist" or not isinstance(checkpoint.model.model[-1], Dist):
        raise ValueError("Checkpoint trong Models không phải YOLO11-dist. Upload đúng pretrained của tác giả.")
    print("Checkpoint:", WEIGHTS, "Classes:", checkpoint.names)
    del checkpoint
''')
markdown("""
    ### 4.2. Đọc calibration CAM_P_F

    In kích thước ảnh và kiểu camera để đối chiếu với dữ liệu.
""")
code('''
    camera = json.loads((CALIB_ROOT / "Camera_Intrinsics.json").read_text(encoding="utf-8-sig"))["CAM_P_F"]
    extrinsic = json.loads((CALIB_ROOT / "Sensor_Extrinsics.json").read_text(encoding="utf-8-sig"))["CAM_P_F"]
    print("CAM_P_F:", camera["image_width"], "x", camera["image_height"], camera["camera_model"])
    print("Extrinsic shape:", np.asarray(extrinsic).shape)
''')
markdown("""
    ## Phần 5 — Chuyển nhãn PHENIKAA 3D sang YOLO 8 cột

    Các cell hàm 5.1–5.3 giữ thứ tự phụ thuộc. Ảnh được undistort với alpha=0.5;
    bbox dùng intrinsic mới và XYZ là tâm hộp trong camera, theo mét. Chỉ dùng cặp
    ảnh–nhãn khớp timestamp; không coi ảnh thiếu nhãn là nền. Sequence không đủ dữ liệu
    được ghi vào `conversion.json` và loại trước khi chia tập.
""")
module_cells("prepare_phenikaa.py", [
    (None, "5.1. Import, tên lớp và đọc nhãn", "Khai báo ba lớp và hàm đọc file nhãn TXT của PHENIKAA."),
    ("box_corners", "5.2. Hộp 3D và đổi hệ toạ độ", "Dựng 8 góc hộp, chuyển sang hệ camera, cắt phần sau mặt phẳng gần."),
    ("projected_label", "5.3. Chiếu hộp ra bbox 2D", "Tạo một dòng nhãn 8 cột: lớp, bbox chuẩn hoá và XYZ theo mét."),
    ("assign_splits", "5.4. Chia train/validation/test theo sequence", "Cố định seed; không trộn frame cùng sequence giữa các tập."),
    ("prepare", "5.5. Hàm chuyển đổi và xuất dữ liệu", "Xuất ảnh, nhãn 8 cột, manifest, thống kê và overlay.")])
markdown("""
    ### 5.6. Chạy chuyển đổi

    Bước này lâu nhất trước khi train; có thể mất vài phút tuỳ số frame.
""")
code('''
    prepare(RAW_ROOT, CALIB_ROOT, DATASET, seed=SEED, ratios=SPLIT_RATIOS,
            split_file=SPLIT_FILE, max_width=MAX_WIDTH, frame_stride=FRAME_STRIDE,
            max_frames_per_sequence=MAX_FRAMES_PER_SEQUENCE,
            overlays_per_sequence=2, alpha=0.5, min_visible=0.1, min_pixels=2.0)
    print("Converted dataset:", DATASET)
''')
markdown("""
    ## Phần 6 — Kiểm tra dữ liệu và cấu hình validation

    Các hàm dưới đây giữ nguyên head/loss tác giả. Adapter validation lấy đúng cặp
    GT–prediction một-một tại IoU 0.5 và chặn fitness vô hạn khi chưa có depth match.
""")
module_cells("train_distance.py", [
    (None, "6.1. Ghép cặp GT với dự đoán", "Ghép một-một theo IoU 0.5, giống thứ tự ghép của fork."),
    ("validation_types", "6.2. Validator và fitness có kiểm tra", "Kế thừa trainer/validator của fork; reset MAE mỗi lần validate, không đổi head/loss."),
    ("validate_dataset", "6.3. Kiểm tra nhãn và rò rỉ sequence", "Kiểm tra tám cột, class ID, bbox, đơn vị, manifest và giao sequence."),
    ("stage_dataset", "6.4. Sao chép dữ liệu sang thư mục ghi được", "Input Kaggle chỉ đọc; copy nhãn và tạo symlink ảnh."),
    ("make_smoke_dataset", "6.5. Tạo tập chạy thử nhỏ", "Tối đa 16 ảnh mỗi split cho smoke train."),
    ("train", "6.6. Hàm fine-tune và lưu cấu hình", "Khởi tạo từ pretrained; ghi hash checkpoint, commit, môi trường và log."),
    ("evaluate", "6.7. Hàm đánh giá", "Detection, MAE/RMSE theo mét, MRE phần trăm và tỷ lệ GT có depth match.")])
markdown("""
    ### 6.8. Chạy kiểm tra dữ liệu đã chuyển
""")
code('''
    dataset_stats = validate_dataset(DATASET)
    print(json.dumps(dataset_stats, indent=2))
    print("Sequence splits:")
    print((DATASET / "split_sequences.json").read_text())
''')
markdown("""
    ## Phần 7 — Xem overlay trước khi train

    Kiểm tra hộp có bám đúng vật thể và Z có hợp lý không. Nếu hộp lệch đồng loạt,
    kiểm tra calibration/chiều extrinsic trước khi tiếp tục. Overlay chỉ là mẫu kiểm tra.
""")
code('''
    import matplotlib.pyplot as plt
    previews = sorted((DATASET / "overlays").glob("*.jpg"))[:6]
    if not previews:
        raise RuntimeError("Chưa có ảnh overlay; kiểm tra bước chuyển đổi.")
    fig, axes = plt.subplots(len(previews), 1, figsize=(16, max(4, len(previews)*5)), squeeze=False)
    for ax, path in zip(axes.ravel(), previews):
        ax.imshow(cv2.cvtColor(cv2.imread(str(path)), cv2.COLOR_BGR2RGB))
        ax.set_title(path.name)
        ax.axis("off")
    plt.tight_layout()
    plt.show()
''')
markdown("""
    ## Phần 8 — Chạy thử 1 epoch

    Dùng tối đa 16 ảnh mỗi split để kiểm tra loader, head ba lớp và loss.
    Checkpoint smoke không phải kết quả nghiên cứu. Giảm batch nếu thiếu VRAM.
""")
code('''
    SMOKE_DATA = make_smoke_dataset(DATASET, WORK / f"phenikaa_smoke_data_{RUN_ID}", limit_per_split=16)
    smoke_weights, _ = train(SMOKE_DATA, WEIGHTS, FORK, WORK / f"phenikaa_smoke_run_{RUN_ID}",
                             batch=min(BATCH, 4), imgsz=IMGSZ, workers=0,
                             seed=SEED, lr0=LR0, device=DEVICE, smoke=True)
    print("Smoke passed:", smoke_weights)
''')
markdown("""
    ## Phần 9 — Fine-tune đầy đủ

    Khởi tạo lại từ pretrained KITTI, không tiếp tục từ model smoke. Tắt augmentation
    hình học/mixing, giữ nguyên loss tác giả. `AMP=False` có thể chậm hơn nhưng tránh
    bước kiểm tra AMP tải một model YOLO tiêu chuẩn khác.
    `best.pt` được chọn theo fitness validation (detection + MAE); không dùng test.
""")
code('''
    BEST, DATA_YAML = None, None
    if RUN_FULL_TRAIN:
        BEST, DATA_YAML = train(DATASET, WEIGHTS, FORK, RUN_DIR,
                                epochs=EPOCHS, batch=BATCH, imgsz=IMGSZ, workers=WORKERS,
                                seed=SEED, lr0=LR0, device=DEVICE)
        print("Best:", BEST)
    else:
        print("Chỉ chạy smoke; bật RUN_FULL_TRAIN để fine-tune đầy đủ.")
''')
markdown("""
    ## Phần 10 — Xem kết quả validation

    Xem diễn biến loss và metric trước khi quyết định chạy test.
""")
code('''
    if BEST is not None:
        import pandas as pd
        from IPython.display import display, Image
        history = pd.read_csv(BEST.parent.parent / "results.csv")
        display(history.tail())
        curves = BEST.parent.parent / "results.png"
        if curves.is_file():
            display(Image(filename=str(curves)))
    else:
        print("Chưa chạy full train.")
''')
markdown("""
    ## Phần 11 — Test cuối cùng (mặc định tắt)

    Chỉ bật RUN_TEST sau khi chốt checkpoint bằng validation. Đánh giá model fine-tune,
    chưa phải so sánh tự động với baseline KITTI bảy lớp. Không có cặp depth hợp lệ thì
    JSON ghi `null`. MRE gốc là tỷ lệ; `MRE_percent` đã nhân 100.
""")
code('''
    if RUN_TEST:
        if BEST is None:
            raise RuntimeError("Chưa có checkpoint fine-tune; không dùng model smoke để test chính thức.")
        report = evaluate(BEST, DATA_YAML, RUN_DIR / "evaluation", split="test",
                          device=DEVICE, imgsz=IMGSZ, batch=BATCH)
        print(json.dumps(report, indent=2))
    else:
        print("Test đang tắt; validation đã chạy trong training.")
''')
markdown("""
    ## Phần 12 — Đóng gói và tải kết quả

    ZIP gồm checkpoint, results.csv, cấu hình, môi trường, manifest và calibration;
    không chứa toàn bộ ảnh đã chuyển. Dùng Save Version để lưu output Kaggle.
""")
code('''
    if BEST is not None:
        provenance = RUN_DIR / "data_provenance"
        provenance.mkdir(exist_ok=True)
        for filename in ("manifest.json", "split_sequences.json", "conversion.json"):
            shutil.copy2(DATASET / filename, provenance / filename)
        for filename in ("Camera_Intrinsics.json", "Sensor_Extrinsics.json"):
            shutil.copy2(CALIB_ROOT / filename, provenance / filename)
        (provenance / "input_paths.json").write_text(
            json.dumps({key: str(value) for key, value in paths.items()}, indent=2), encoding="utf-8")
        archive = shutil.make_archive(str(WORK / f"phenikaa_finetune_{RUN_ID}"), "zip", RUN_DIR)
        from IPython.display import FileLink, display
        display(FileLink(archive))
    else:
        print("Chưa chạy full train nên chưa tạo gói model chính thức.")
''')
markdown("""
    Nguồn: [YOLO11-dist](https://github.com/daflh/yolo11-distance-estimation),
    [PHENIKAA devkit](https://github.com/phenikaa-dataset/phenikaa-devkit).
    MAE 0.981 m / MRE 4.48% trên KITTI là kết quả tác giả, không phải kết quả PHENIKAA của notebook.
""")
cell_labels = [
    "Tên input Kaggle", "Tham số chuyển dữ liệu", "Tham số huấn luyện", "Thư mục làm việc",
    "Hàm tìm thư mục mount", "Hàm chọn ứng viên", "Hàm kiểm tra override",
    "Hàm xác định ba đường dẫn", "Chạy tìm dữ liệu, calibration và checkpoint",
    "Tải fork", "Cài fork và thư viện", "Import và kiểm tra GPU",
    "Kiểm tra checkpoint", "Đọc calibration",
    "Hàm đọc nhãn", "Hàm hộp 3D", "Hàm chiếu bbox", "Hàm chia sequence",
    "Hàm chuyển đổi dữ liệu", "Chạy chuyển đổi PHENIKAA",
    "Hàm ghép cặp", "Validator và fitness", "Hàm kiểm tra nhãn 8 cột",
    "Hàm sao chép dữ liệu", "Hàm tạo dữ liệu chạy thử", "Hàm fine-tune", "Hàm đánh giá",
    "Chạy kiểm tra dữ liệu đã chuyển", "Hiển thị overlay", "Chạy thử 1 epoch",
    "Chạy fine-tune đầy đủ", "Xem kết quả validation", "Đánh giá test tùy chọn",
    "Đóng gói và tải checkpoint",
]
numbered_cells = []
code_number = 0
for cell in cells:
    if cell["cell_type"] == "code":
        code_number += 1
        label = f"**Ô code {code_number:02d} — {cell_labels[code_number - 1]}**"
        cell["metadata"]["code_number"] = code_number
        if numbered_cells and numbered_cells[-1]["cell_type"] == "markdown":
            previous = "".join(numbered_cells[-1]["source"])
            numbered_cells[-1]["source"] = (previous.rstrip() + "\n\n" + label + "\n").splitlines(True)
        else:
            numbered_cells.append({"cell_type": "markdown", "metadata": {},
                                   "source": [label + "\n"]})
    numbered_cells.append(cell)
if code_number != len(cell_labels):
    raise ValueError("Update cell_labels when adding or removing a code cell")
cells = numbered_cells
notebook = {"nbformat": 4, "nbformat_minor": 5, "cells": cells,
            "metadata": {"kernelspec": {"display_name": "Python 3", "language": "python", "name": "python3"},
                         "language_info": {"name": "python", "version": "3.11"}}}
for index, cell in enumerate(cells):
    cell["id"] = f"phenikaa-{index:02d}"

target = HERE / "phenikaa_yolo11_dist_finetune.ipynb"
target.write_text(json.dumps(notebook, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
print(target)
