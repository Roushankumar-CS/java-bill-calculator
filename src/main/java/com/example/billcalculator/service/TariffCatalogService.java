package com.example.billcalculator.service;

import com.example.billcalculator.config.TariffProperties;
import com.example.billcalculator.model.StatePreset;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Provides read-only access to YAML-configured state tariff presets.
 */
@Service
public class TariffCatalogService {

    private final TariffProperties tariffProperties;

    public TariffCatalogService(TariffProperties tariffProperties) {
        this.tariffProperties = tariffProperties;
    }

    public String currency() {
        return tariffProperties.currency();
    }

    public String defaultStateId() {
        return tariffProperties.defaultState();
    }

    public List<StatePreset> allStates() {
        return tariffProperties.states().keySet().stream()
                .map(tariffProperties::toStatePreset)
                .toList();
    }

    public StatePreset getState(String stateId) {
        String resolved = (stateId == null || stateId.isBlank()) ? tariffProperties.defaultState() : stateId;
        return tariffProperties.toStatePreset(resolved);
    }
}
