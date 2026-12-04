package com.classvoice.repo;

import com.classvoice.domain.IdentityLookup;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdentityLookupRepository extends JpaRepository<IdentityLookup, Long> {
    List<IdentityLookup> findTop50ByOrderByCreatedAtDesc();
}
