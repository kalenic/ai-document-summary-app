package com.example.documentsummary.extraction;

import com.example.documentsummary.extraction.model.DocumentExtractionInput;
import com.example.documentsummary.extraction.model.ExtractedDocument;
import com.example.documentsummary.storage.ProcessingInputFile;

public interface DocumentExtractor {
    ExtractedDocument extract(ProcessingInputFile inputFile, DocumentExtractionInput input);
}
