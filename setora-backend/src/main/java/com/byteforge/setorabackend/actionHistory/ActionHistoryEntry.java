package com.byteforge.setorabackend.actionHistory;

import com.byteforge.setorabackend.common.event.ActionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "action_history",
        indexes = @Index(name = "idx_action_history_actor", columnList = "actor_id, occurred_at"))
@Getter
@Setter
public class ActionHistoryEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    // plain id, not a relation: keeps this feature decoupled from users
    @Column(name = "actor_id", nullable = false)
    private Integer actorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ActionType type;

    @Column(nullable = false)
    private String title;

    // snapshot of the affected object, as shown to the user
    @JdbcTypeCode(SqlTypes.JSON)
    private String payload;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;
}
