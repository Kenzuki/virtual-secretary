package com.worksphere.secretary.api.booking.dto;

/**
 * Statistics summary for appointments.
 */
public record AppointmentStatisticsResponse(
        long totalAppointments,
        long upcomingAppointments,
        long completedAppointments,
        long cancelledAppointments
) {
}
