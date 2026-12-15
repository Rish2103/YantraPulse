"""Verify exported yantrapulse_fault_v1.tflite FlatBuffer schema & TFL3 header."""
from pathlib import Path
from train_mimii_litert import load_tflite_schema


def main():
    model_path = Path(__file__).resolve().parent / ".." / "app" / "src" / "main" / "assets" / "yantrapulse_fault_v1.tflite"
    raw = model_path.read_bytes()
    assert raw[4:8] == b"TFL3", f"Missing TFL3 magic header: {raw[4:8]}"

    tfl = load_tflite_schema()
    model = tfl.Model.GetRootAsModel(raw, 0)
    sg = model.Subgraphs(0)
    print(f"Verified TFL3 Model: {model.Description().decode()} ({len(raw)} bytes)")
    print(f"Subgraph '{sg.Name().decode()}': {sg.InputsLength()} inputs, {sg.OutputsLength()} outputs, {sg.OperatorsLength()} operators")
    for i in range(sg.InputsLength()):
        t = sg.Tensors(sg.Inputs(i))
        print(f"  Input[{i}]: {t.Name().decode()} shape={t.ShapeAsNumpy().tolist()}")
    for i in range(sg.OutputsLength()):
        t = sg.Tensors(sg.Outputs(i))
        print(f"  Output[{i}]: {t.Name().decode()} shape={t.ShapeAsNumpy().tolist()}")


if __name__ == "__main__":
    main()
