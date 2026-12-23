package com.documind.dto;

import com.documind.entity.MessageSource;

/** @param page null for TXT files, which are cited by chunk */
public record SourceResponse(String document, Integer page, Integer chunk, double score) {

    public static SourceResponse from(MessageSource source) {
        return new SourceResponse(
                source.getDocumentName(), source.getPage(), source.getChunkIndex(), source.getScore());
    }
}
