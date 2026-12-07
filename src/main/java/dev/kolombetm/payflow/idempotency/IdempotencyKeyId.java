package dev.kolombetm.payflow.idempotency;

import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.UUID;

@Embeddable
public record IdempotencyKeyId(UUID userId, String key) implements Serializable {}
