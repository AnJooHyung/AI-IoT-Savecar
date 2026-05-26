from simulator.dataset_loader import DatasetLoader
from simulator.scenario_effects import apply_scenario_effects, base_sensor_state


def _base_for_drive():
    loader = DatasetLoader()
    row, _ = loader.next_row(throttle=45, gear="D", current_index=0)
    return base_sensor_state(row)


def test_normal_keeps_base_sensor_values():
    base = _base_for_drive()

    adjusted = apply_scenario_effects(base, "NORMAL", throttle=30, brake=0, sample_index=3)

    assert adjusted.to_dict() == base.to_dict()


def test_coolant_leak_overheat_raises_coolant_temperature_even_at_moderate_load():
    base = _base_for_drive()

    adjusted = apply_scenario_effects(base, "COOLANT_LEAK_OVERHEAT", throttle=30, brake=0, sample_index=8)

    assert adjusted.coolant_temp >= 100.0
    assert adjusted.coolant_temp > base.coolant_temp
    assert adjusted.engine_load <= max(base.engine_load + 20.0, 65.0)


def test_belt_slip_voltage_unstable_drops_voltage_without_spiking_rpm():
    base = _base_for_drive()

    adjusted = apply_scenario_effects(base, "BELT_SLIP_VOLTAGE_UNSTABLE", throttle=45, brake=0, sample_index=4)

    assert 11.0 <= adjusted.voltage <= 12.6
    assert adjusted.voltage < base.voltage
    assert adjusted.engine_rpm == base.engine_rpm


def test_fuel_system_rich_biases_fuel_flow_and_trims_positive():
    base = _base_for_drive()

    adjusted = apply_scenario_effects(base, "FUEL_SYSTEM_RICH", throttle=45, brake=0, sample_index=4)

    assert adjusted.fuel_flow_rate_hour > base.fuel_flow_rate_hour
    assert adjusted.fuel_flow_rate_minute > base.fuel_flow_rate_minute
    assert adjusted.fuel_trim_bank_1_short_term > base.fuel_trim_bank_1_short_term
    assert adjusted.fuel_trim_bank_1_long_term > base.fuel_trim_bank_1_long_term


def test_exhaust_incomplete_combustion_reduces_output_for_load():
    base = _base_for_drive()

    adjusted = apply_scenario_effects(base, "EXHAUST_INCOMPLETE_COMBUSTION", throttle=55, brake=0, sample_index=5)

    assert adjusted.engine_load >= base.engine_load
    assert adjusted.engine_kw < base.engine_kw
    assert adjusted.horsepower < base.horsepower
    assert adjusted.fuel_trim_bank_1_short_term != base.fuel_trim_bank_1_short_term


def test_diesel_smoke_air_intake_raises_load_and_hurts_output():
    base = _base_for_drive()

    adjusted = apply_scenario_effects(base, "DIESEL_SMOKE_AIR_INTAKE", throttle=45, brake=0, sample_index=6)

    assert adjusted.engine_load > base.engine_load
    assert adjusted.fuel_flow_rate_hour > base.fuel_flow_rate_hour
    assert adjusted.engine_kw < base.engine_kw
    assert adjusted.intake_manifold_pressure != base.intake_manifold_pressure


def test_burning_rubber_belt_increases_vibration_and_voltage_noise():
    base = _base_for_drive()

    adjusted = apply_scenario_effects(base, "BURNING_RUBBER_BELT", throttle=45, brake=0, sample_index=7)

    assert adjusted.voltage < base.voltage
    assert adjusted.acceleration_total > base.acceleration_total
    assert adjusted.g_x != base.g_x
    assert adjusted.g_y != base.g_y
    assert adjusted.g_z != base.g_z
