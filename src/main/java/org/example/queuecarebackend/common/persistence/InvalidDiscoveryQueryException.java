package org.example.queuecarebackend.common.persistence;

public class InvalidDiscoveryQueryException extends RuntimeException {
    public InvalidDiscoveryQueryException(String message) {
        super(message);
    }
}
