package com.example.documentsummary.text;

import com.example.documentsummary.text.model.NormalizedText;
import org.springframework.stereotype.Service;

import java.util.regex.Pattern;

@Service
public class DefaultExtractedTextNormalizer implements ExtractedTextNormalizer {

    private static final Pattern UNSUPPORTED_CONTROL_CHARS = Pattern.compile("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F]");
    private static final Pattern REPEATED_SPACES_OR_TABS = Pattern.compile("[ \\t]{2,}");
    private static final Pattern EXCESSIVE_BLANK_LINES = Pattern.compile("\\n{3,}");

    @Override
    public NormalizedText normalize(String rawText) {
        if (rawText == null) {
            return new NormalizedText("");
        }

        String normalized = removeLeadingBom(rawText)
                .replace('\u00A0', ' ')
                .replace("\r\n", "\n")
                .replace('\r', '\n');

        normalized = UNSUPPORTED_CONTROL_CHARS.matcher(normalized).replaceAll("");
        normalized = REPEATED_SPACES_OR_TABS.matcher(normalized).replaceAll(" ");
        normalized = EXCESSIVE_BLANK_LINES.matcher(normalized).replaceAll("\n\n");
        normalized = normalized.trim();

        return new NormalizedText(normalized);
    }

    private String removeLeadingBom(String text) {
        String result = text;

        while (result.startsWith("\uFEFF")) {
            result = result.substring(1);
        }

        while (result.startsWith("ï»¿")) {
            result = result.substring("ï»¿".length());
        }

        while (result.startsWith("∩╗┐")) {
            result = result.substring("∩╗┐".length());
        }

        return result;
    }
}
