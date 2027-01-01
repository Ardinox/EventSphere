package com.api.eventsphere.event.repositories.specifications;

import com.api.eventsphere.event.entity.EventRegistration;
import com.api.eventsphere.event.enums.RegistrationStatus;
import com.api.eventsphere.event.enums.VerificationStatus;
import org.springframework.data.jpa.domain.Specification;

public class EventRegistrationSpecification {

    private EventRegistrationSpecification() {}

    public static Specification<EventRegistration> belongsToEvent(
            Long eventId) {

        return (root, query, cb) ->
                cb.equal(root.get("event").get("id"), eventId);
    }

    public static Specification<EventRegistration> hasRegistrationStatus(
            RegistrationStatus status) {

        return (root, query, cb) ->
                status == null ? cb.conjunction() :
                        cb.equal(root.get("registrationStatus"), status);
    }

    public static Specification<EventRegistration> hasVerificationStatus(
            VerificationStatus status) {

        return (root, query, cb) ->
                status == null ? cb.conjunction() :
                        cb.equal(root.get("verificationStatus"), status);
    }

    public static Specification<EventRegistration> searchAttendee(
            String search) {

        return (root, query, cb) -> {

            if (search == null || search.isBlank()) {
                return cb.conjunction();
            }

            String pattern = "%" + search.trim().toLowerCase() + "%";

            var user = root.join("user");

            return cb.or(
                    cb.like(
                            cb.lower(user.get("fullName")),
                            pattern
                    ),
                    cb.like(
                            cb.lower(user.get("email")),
                            pattern
                    )
            );
        };
    }
}