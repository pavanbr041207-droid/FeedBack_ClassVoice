package com.classvoice.web;

import com.classvoice.domain.FeedbackSession;
import com.classvoice.domain.SessionStatus;

public record SessionRow(FeedbackSession session, SessionStatus status, long submissions) {

    public FeedbackSession getSession() {
        return session;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public long getSubmissions() {
        return submissions;
    }
}
