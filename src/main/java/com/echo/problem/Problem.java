package com.echo.problem;

import com.echo.authority.Authority;
import com.echo.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "problems")
public class Problem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // LAZY: don't load the author unless asked. Queries that need it fetch it explicitly (see ProblemRepository).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false, updatable = false)
    private User author;

    @Column(nullable = false, length = 140)
    private String title;

    @Column(nullable = false, length = 5000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProblemStatus status;

    @Column(nullable = false, length = 120)
    private String locality;

    private Double latitude;

    private Double longitude;

    // updatable = false: only ProblemRepository.changeVoiceCount may change it. Otherwise saving a
    // problem for another reason would write back an old count and erase newer voices.
    @Column(name = "voice_count", nullable = false, updatable = false)
    private int voiceCount;

    /** The last authority contacted. Null until the first escalation. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_authority_id")
    private Authority currentAuthority;

    @Column(name = "respond_by")
    private Instant respondBy;

    @Column(name = "acknowledged_at")
    private Instant acknowledgedAt;

    @Column(name = "response_token_hash", length = 64)
    private String responseTokenHash;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    // Optimistic locking: two concurrent updates to the same row can't silently overwrite each other.
    @Version
    private Long version;

    protected Problem() {
    }

    public Problem(User author, String title, String description, Category category,
                   String locality, Double latitude, Double longitude) {
        this.author = author;
        this.title = title;
        this.description = description;
        this.category = category;
        this.locality = locality;
        this.latitude = latitude;
        this.longitude = longitude;
        this.status = ProblemStatus.OPEN;
        this.voiceCount = 0;
    }

    public void escalateTo(Authority authority, Instant deadline, String tokenHash) {
        moveTo(authority.getLevel().status());
        this.currentAuthority = authority;
        this.respondBy = deadline;
        this.responseTokenHash = tokenHash;
        this.acknowledgedAt = null;
    }

    public void acknowledge(Instant newDeadline) {
        this.acknowledgedAt = Instant.now();
        this.respondBy = newDeadline;
    }

    public void resolve() {
        moveTo(ProblemStatus.RESOLVED);
        stopWaiting();
    }

    public void close() {
        moveTo(ProblemStatus.CLOSED);
        stopWaiting();
    }

    public boolean isOverdue(Instant now) {
        return respondBy != null && !respondBy.isAfter(now);
    }

    /** The only place the status changes, so an illegal jump is impossible. */
    private void moveTo(ProblemStatus next) {
        if (!status.canMoveTo(next)) {
            throw new IllegalStateException("A problem can't go from " + status + " to " + next);
        }
        this.status = next;
    }

    private void stopWaiting() {
        this.respondBy = null;
        this.responseTokenHash = null;
    }

    public UUID getId() {
        return id;
    }

    public User getAuthor() {
        return author;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Category getCategory() {
        return category;
    }

    public ProblemStatus getStatus() {
        return status;
    }

    public String getLocality() {
        return locality;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public int getVoiceCount() {
        return voiceCount;
    }

    public Authority getCurrentAuthority() {
        return currentAuthority;
    }

    public Instant getRespondBy() {
        return respondBy;
    }

    public Instant getAcknowledgedAt() {
        return acknowledgedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
