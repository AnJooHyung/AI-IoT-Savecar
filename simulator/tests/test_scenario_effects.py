from simulator.dataset_loader import DatasetLoader
from simulator.scenario_effects import apply_scenario_effects, base_sensor_state


def test_dpf_blockage_increases_exhaust_related_signals():
    loader = DatasetLoader()
    row, _ = loader.next_row(throttle=45, gear="D", current_index=0)
    base = base_sensor_state(row)

    adjusted = apply_scenario_effects(base, "DPF_BLOCKAGE", throttle=45, brake=0)

    assert adjusted.dpf_bank1_delta_pressure > base.dpf_bank1_delta_pressure
    assert adjusted.exhaust_pressure_bank1 > base.exhaust_pressure_bank1
    assert adjusted.egr_error > base.egr_error
    assert adjusted.dpf_bank1_inlet_temp > base.dpf_bank1_inlet_temp


def test_cooling_degradation_increases_coolant_related_signals():
    loader = DatasetLoader()
    row, _ = loader.next_row(throttle=50, gear="D", current_index=0)
    base = base_sensor_state(row)

    adjusted = apply_scenario_effects(base, "COOLING_DEGRADATION", throttle=50, brake=0)

    assert adjusted.coolant_temp > base.coolant_temp
    assert adjusted.engine_load >= base.engine_load
    assert adjusted.fuel_flow_rate > base.fuel_flow_rate


def test_normal_keeps_base_sensor_values():
    loader = DatasetLoader()
    row, _ = loader.next_row(throttle=30, gear="D", current_index=0)
    base = base_sensor_state(row)

    adjusted = apply_scenario_effects(base, "NORMAL", throttle=30, brake=0)

    assert adjusted.to_dict() == base.to_dict()
