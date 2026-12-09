package com.byteforge.setorabackend.actionHistory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActionHistoryRepository extends JpaRepository<ActionHistoryEntry, Long> {

    Page<ActionHistoryEntry> findByActorId(int actorId, Pageable pageable);
}
