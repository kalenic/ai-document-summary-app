package com.example.documentsummary.text.token;

import org.springframework.stereotype.Component;

@Component
public class CharacterBasedRoughTokenEstimator implements RoughTokenEstimator {

    @Override
    public int estimate(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        return (int) Math.ceil(text.length() / 4.0);
    }
}
