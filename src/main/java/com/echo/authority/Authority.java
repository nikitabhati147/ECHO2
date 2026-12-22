package com.echo.authority;

import com.echo.problem.Category;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

/** An entry in the curated directory of people/organisations a problem can be escalated to. */
@Entity
@Table(name = "authorities")
public class Authority {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(nullable = false)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AuthorityLevel level;

    /** Null means this authority handles every category. */
    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private Category category;

    /** Null means this authority covers every place. */
    @Column(length = 120)
    private String locality;

    /** Only verified authorities are ever emailed. */
    @Column(nullable = false)
    private boolean verified;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Authority() {
    }

    public Authority(String name, String email, AuthorityLevel level, Category category, String locality) {
        this.name = name;
        this.email = email;
        this.level = level;
        this.category = category;
        this.locality = locality;
        this.verified = false;
    }

    public void verify() {
        this.verified = true;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public AuthorityLevel getLevel() {
        return level;
    }

    public Category getCategory() {
        return category;
    }

    public String getLocality() {
        return locality;
    }

    public boolean isVerified() {
        return verified;
    }
}
