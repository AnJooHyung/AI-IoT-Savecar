from pathlib import Path

from simulator.dataset_loader import CANONICAL_FIELDS, DATASET_PATH, LEGACY_COMPAT_SIGNALS, DatasetLoader


def test_dataset_loader_prefers_new_final_dataset_file():
    loader = DatasetLoader()

    assert DATASET_PATH == Path("/Users/youbin/Desktop/car/final_dataset (1).csv")
    assert loader.dataset_path == DATASET_PATH
    assert loader.dataset_path.exists()
    assert len(loader.rows) > 0


def test_dataset_loader_maps_required_csv_columns():
    loader = DatasetLoader()
    row = loader.rows[0]

    assert CANONICAL_FIELDS["engine_rpm"] == "EngineRPM(RPM)"
    assert CANONICAL_FIELDS["speed_obd"] == "Speed(OBD)(KM/h)"
    assert CANONICAL_FIELDS["voltage"] == "Voltage(OBDAdapter)(V)"
    assert CANONICAL_FIELDS["fuel_trim_bank_1_short_term"] == "FuelTrimBank1ShortTerm(%)"
    assert row.engine_rpm >= 0
    assert row.speed_obd >= 0
    assert isinstance(row.voltage, float)
    assert isinstance(row.engine_kw, float)
    assert isinstance(row.g_x, float)


def test_dataset_loader_keeps_legacy_compatibility_signals_derived():
    assert "egr_error" in LEGACY_COMPAT_SIGNALS
    assert "mass_air_flow_rate" in LEGACY_COMPAT_SIGNALS


def test_dataset_loader_can_pick_drive_and_idle_rows():
    loader = DatasetLoader()

    drive_row, next_index = loader.next_row(throttle=45, gear="D", current_index=0)
    park_row, idle_index = loader.next_row(throttle=0, gear="P", current_index=0)

    assert drive_row.engine_rpm > 0
    assert drive_row.speed_obd >= 0
    assert next_index >= 0
    assert park_row.engine_rpm > 0
    assert park_row.speed_obd >= 0
    assert idle_index >= 0
