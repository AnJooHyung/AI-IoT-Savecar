from simulator.dataset_loader import COLUMN_MAP, DATASET_PATH, DERIVED_SIGNALS, DatasetLoader


def test_dataset_loader_reads_final_dataset():
    loader = DatasetLoader()

    assert DATASET_PATH.exists()
    assert len(loader.rows) > 0


def test_dataset_loader_has_real_csv_column_mapping():
    loader = DatasetLoader()

    assert COLUMN_MAP["engine_rpm"] == "EngineRPM(RPM)"
    assert COLUMN_MAP["speed_obd"] == "Speed(OBD)(KM/h)"
    assert loader.rows[0].engine_rpm >= 0
    assert loader.rows[0].speed_obd >= 0
    assert "egr_error" in DERIVED_SIGNALS


def test_dataset_loader_can_pick_drive_row():
    loader = DatasetLoader()

    row, next_index = loader.next_row(throttle=45, gear="D", current_index=0)

    assert row.engine_rpm > 0
    assert row.speed_obd >= 0
    assert next_index >= 0
