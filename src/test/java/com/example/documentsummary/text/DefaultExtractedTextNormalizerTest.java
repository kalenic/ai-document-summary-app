package com.example.documentsummary.text;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultExtractedTextNormalizerTest {

    private final DefaultExtractedTextNormalizer normalizer = new DefaultExtractedTextNormalizer();

    @Test
    void nullBecomesEmpty() {
        assertThat(normalizer.normalize(null).value()).isEmpty();
    }

    @Test
    void blankBecomesEmpty() {
        assertThat(normalizer.normalize("   ").value()).isEmpty();
    }

    @Test
    void replacesNbspWithNormalSpace() {
        assertThat(normalizer.normalize("hello\u00A0world").value()).isEqualTo("hello world");
    }

    @Test
    void normalizesCrLfAndCrToLf() {
        assertThat(normalizer.normalize("line1\r\nline2\rline3").value()).isEqualTo("line1\nline2\nline3");
    }

    @Test
    void removesUnsupportedControlCharacters() {
        assertThat(normalizer.normalize("a\u0001b\u0007c").value()).isEqualTo("abc");
    }

    @Test
    void preservesNewlineAndTab() {
        assertThat(normalizer.normalize("a\tb\nc").value()).isEqualTo("a\tb\nc");
    }

    @Test
    void collapsesRepeatedSpacesAndTabs() {
        assertThat(normalizer.normalize("hello    world\t\there").value()).isEqualTo("hello world here");
    }

    @Test
    void collapsesExcessiveBlankLines() {
        assertThat(normalizer.normalize("para1\n\n\n\npara2").value()).isEqualTo("para1\n\npara2");
    }

    @Test
    void preservesParagraphBoundaries() {
        assertThat(normalizer.normalize("first\n\nsecond").value()).isEqualTo("first\n\nsecond");
    }

    @Test
    void trimsLeadingAndTrailingWhitespace() {
        assertThat(normalizer.normalize("  hello  ").value()).isEqualTo("hello");
    }
}
