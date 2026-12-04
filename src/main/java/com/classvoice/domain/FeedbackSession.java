package com.classvoice.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "feedback_sessions")
public class FeedbackSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 16)
    private String code;

    @Column(nullable = false, length = 150)
    private String title;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "teacher_user_id", nullable = false)
    private User teacher;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "section_id", nullable = false)
    private Section section;

    @Column(name = "opens_at", nullable = false)
    private Instant opensAt;

    @Column(name = "closes_at", nullable = false)
    private Instant closesAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "notified_at")
    private Instant notifiedAt;

    @Column(name = "reminder_notified_at")
    private Instant reminderNotifiedAt;

    @Column(name = "eligible_count", nullable = false)
    private int eligibleCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected FeedbackSession() {
    }

    public FeedbackSession(String code, String title, User teacher, Subject subject, Section section,
                           Instant opensAt, Instant closesAt, int eligibleCount) {
        this.code = code;
        this.title = title;
        this.teacher = teacher;
        this.subject = subject;
        this.section = section;
        this.opensAt = opensAt;
        this.closesAt = closesAt;
        this.eligibleCount = eligibleCount;
        this.createdAt = Instant.now();
    }

    public SessionStatus statusAt(Instant now) {
        if (cancelledAt != null) {
            return SessionStatus.CANCELLED;
        }
        if (closedAt != null || !now.isBefore(closesAt)) {
            return SessionStatus.ENDED;
        }
        if (now.isBefore(opensAt)) {
            return SessionStatus.NOT_STARTED;
        }
        return SessionStatus.ACTIVE;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getTitle() { return title; }
    public User getTeacher() { return teacher; }
    public Subject getSubject() { return subject; }
    public Section getSection() { return section; }
    public Instant getOpensAt() { return opensAt; }
    public Instant getClosesAt() { return closesAt; }
    public Instant getClosedAt() { return closedAt; }
    public Instant getCancelledAt() { return cancelledAt; }
    public Instant getNotifiedAt() { return notifiedAt; }
    public int getEligibleCount() { return eligibleCount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReminderNotifiedAt() { return reminderNotifiedAt; }
    public void markReminded(Instant when) { this.reminderNotifiedAt = when; }
    public void reschedule(String title, Instant opensAt, Instant closesAt) {
        this.title = title;
        this.opensAt = opensAt;
        this.closesAt = closesAt;
    }
    public void extendTo(Instant closesAt) {
        this.closesAt = closesAt;
        this.reminderNotifiedAt = null;
    }
    public void close(Instant when) { this.closedAt = when; }
    public void cancel(Instant when) { this.cancelledAt = when; }
    public void markNotified(Instant when, int eligible) { this.notifiedAt = when; this.eligibleCount = eligible; }
}
