package com.example.documentsummary.ai.profile;

import com.example.documentsummary.ai.model.AiSummaryMode;

import java.util.List;

public interface AiProfileRepository {

    List<AiProfile> findEnabledProfiles();

    List<AiProfile> findEnabledProfilesByMode(AiSummaryMode mode);
}
