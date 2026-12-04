package com.classvoice.service;

import com.classvoice.domain.FeedbackSession;
import com.classvoice.domain.SessionStatus;
import com.classvoice.repo.FeedbackSessionRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Background housekeeping: session-open notifications and graduation deactivation. Safe to run repeatedly. */
@Service
public class LifecycleService {

    private final FeedbackSessionRepository sessions;
    private final FeedbackSessionService sessionService;
    private final StudentService students;
    private final AppTime time;

    public LifecycleService(FeedbackSessionRepository sessions, FeedbackSessionService sessionService,
                            StudentService students, AppTime time) {
        this.sessions = sessions;
        this.sessionService = sessionService;
        this.students = students;
        this.time = time;
    }

    @Scheduled(fixedDelayString = "${classvoice.lifecycle.interval-ms:60000}", initialDelay = 30000)
    public void scheduledRun() {
        run();
    }

    @Transactional
    public void run() {
        List<FeedbackSession> due = sessions.findNeedingOpenNotification(time.now());
        for (FeedbackSession s : due) {
            if (sessionService.status(s) == SessionStatus.ACTIVE) {
                sessionService.notifyOpen(s);
            } else {
                // the window already passed: mark done without notifying anyone
                s.markNotified(time.now(), s.getEligibleCount());
            }
        }
        Instant now = time.now();
        for (FeedbackSession s : sessions.findNeedingReminder(now, now.plus(Duration.ofHours(24)),
                now.minus(Duration.ofHours(12)))) {
            sessionService.sendClosingReminder(s);
        }
        students.deactivateGraduated(LocalDate.now(time.zone()));
    }
}
