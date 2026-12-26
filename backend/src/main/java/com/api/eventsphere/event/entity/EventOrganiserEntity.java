package com.api.eventsphere.event.entity;

import com.api.eventsphere.event.enums.OrganiserRole;
import com.api.eventsphere.user.entities.AppUser;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "event_organizers",
    uniqueConstraints = {
        @UniqueConstraint(
                name = "uk_event_organizers_event_user",
                columnNames = {"event_id", "user_id"}
        )
    }
)
@Getter @Setter @NoArgsConstructor
public class EventOrganiserEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch=FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrganiserRole role;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

}
