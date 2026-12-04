package com.classvoice.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "teacher_assignments")
public class TeacherAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "teacher_user_id", nullable = false)
    private User teacher;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "section_id", nullable = false)
    private Section section;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TeacherAssignment() {
    }

    public TeacherAssignment(User teacher, Subject subject, Section section) {
        this.teacher = teacher;
        this.subject = subject;
        this.section = section;
        this.active = true;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public User getTeacher() { return teacher; }
    public Subject getSubject() { return subject; }
    public Section getSection() { return section; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
