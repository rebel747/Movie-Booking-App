package com.scaler.bookMyShow.Model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "users")
public class User extends BaseEntity {
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    /** BCrypt hash. Guest and simulated users hold "!", which no password can match. */
    private String password;

    private boolean guest;
}
