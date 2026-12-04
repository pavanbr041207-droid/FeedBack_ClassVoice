package com.classvoice.web;

import com.classvoice.repo.UserRepository;
import com.classvoice.service.UserService;
import java.security.Principal;
import org.springframework.stereotype.Component;

/** Maps the signed-in principal to the users.id stored in audit entries (null if not found). */
@Component
public class ActorResolver {

    private final UserRepository users;

    public ActorResolver(UserRepository users) {
        this.users = users;
    }

    public Long id(Principal principal) {
        if (principal == null) {
            return null;
        }
        return users.findByUsername(UserService.normalize(principal.getName()))
                .map(u -> u.getId())
                .orElse(null);
    }
}
