package org.bedrock2java.e01.bedrock;

import org.bedrock2java.e01.Ports.Bytes;

/** Bytes are immutable by the e01/v1 value contract. */
public record Asset(String path, Bytes png, String sha256) {}
