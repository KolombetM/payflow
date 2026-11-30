package dev.kolombetm.payflow.user;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name='users')
public class AppUser {
    @Id
    UUID id;
    String userName;
    String password;
    @Enumerated(EnumType.STRING)
    UserRole role;
    Instant createdAt;

    public UUID getId() {
        return id;
    }

    public String getUserName() {
        return userName;
    }

    public String getPassword() {
        return password;
    }

    public UserRole getRole() {
        return role;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
