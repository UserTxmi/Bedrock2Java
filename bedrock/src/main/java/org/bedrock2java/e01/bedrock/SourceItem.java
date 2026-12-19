package org.bedrock2java.e01.bedrock;

import java.util.UUID;

/** A typed, validated source projection; null glint distinguishes omission from explicit false. */
public record SourceItem(UUID pack, String itemPath, String id, String name, int stack,
                         String iconKey, Boolean glint) {}
