package com.smartcampus.booking.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DecisionReservationRequest(@NotNull Boolean confirmer, @Size(max = 200) String motif) {
}
