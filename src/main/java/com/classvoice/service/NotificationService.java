package com.classvoice.service;

import com.classvoice.domain.Notification;
import com.classvoice.domain.RoleName;
import com.classvoice.domain.User;
import com.classvoice.domain.UserStatus;
import com.classvoice.repo.NotificationRepository;
import com.classvoice.repo.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Free in-app notifications. Never put passwords or other secrets in a notification. */
@Service
public class NotificationService {

    private final NotificationRepository repository;
    private final UserRepository users;

    public NotificationService(NotificationRepository repository, UserRepository users) {
        this.repository = repository;
        this.users = users;
    }

    @Transactional
    public void notify(Long userId, String title, String message, String link) {
        repository.save(new Notification(userId, title, message, link));
    }

    @Transactional
    public void notifyAdmins(String title, String message, String link) {
        for (User admin : users.findByRole_NameAndStatusOrderByUsernameAsc(RoleName.COLLEGE_ADMIN, UserStatus.ACTIVE)) {
            repository.save(new Notification(admin.getId(), title, message, link));
        }
    }

    @Transactional(readOnly = true)
    public List<Notification> listFor(Long userId) {
        return repository.findTop100ByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return userId == null ? 0 : repository.countByUserIdAndReadAtIsNull(userId);
    }

    @Transactional
    public void markAllRead(Long userId) {
        for (Notification n : repository.findTop100ByUserIdOrderByCreatedAtDesc(userId)) {
            n.markRead();
        }
    }
}
