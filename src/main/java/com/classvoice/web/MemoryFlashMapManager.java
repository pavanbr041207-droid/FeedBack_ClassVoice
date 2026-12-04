package com.classvoice.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.support.AbstractFlashMapManager;

/**
 * Redirect "flash" messages (including a temporary password shown once after an admin action) are kept in memory,
 * keyed by the HTTP session id, instead of inside the session. With database-backed sessions this keeps one-time
 * passwords out of the sessions table. The bean name must be flashMapManager for Spring MVC to pick it up.
 */
@Component("flashMapManager")
public class MemoryFlashMapManager extends AbstractFlashMapManager {

    private final Map<String, List<FlashMap>> store = new ConcurrentHashMap<>();

    @Override
    protected List<FlashMap> retrieveFlashMaps(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? null : store.get(session.getId());
    }

    @Override
    protected void updateFlashMaps(List<FlashMap> flashMaps, HttpServletRequest request, HttpServletResponse response) {
        store.values().removeIf(maps -> maps.stream().allMatch(FlashMap::isExpired));
        HttpSession session = request.getSession();
        if (flashMaps.isEmpty()) {
            store.remove(session.getId());
        } else {
            store.put(session.getId(), flashMaps);
        }
    }
}
