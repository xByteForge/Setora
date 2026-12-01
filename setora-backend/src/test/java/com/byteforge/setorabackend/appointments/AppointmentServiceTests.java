package  com.byteforge.setorabackend.appointments;

import com.byteforge.setorabackend.appointment.AppointmentRepository;
import com.byteforge.setorabackend.appointment.AppointmentService;
import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.appointment.dtos.AppointmentsTodaySummaryDto;
import com.byteforge.setorabackend.appointment.dtos.AppointmentsTodaySummaryProjection;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.service.BusinessService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTests {

    @Mock
    private BusinessService businessService;

    @Mock
    private AppointmentRepository appointmentRepository;

    @InjectMocks
    private AppointmentService appointmentService;

    @Test
    void getDailySummary_validBusinessAndDate_calculatesTimezoneBoundsAndMapsDto() {
        // Arrange
        int businessId = 42;
        LocalDate date = LocalDate.of(2026, 11, 23);
        ZoneId zone = ZoneId.of("Europe/Bucharest"); // UTC+2 in November

        Business business = mock(Business.class);
        when(business.getTimezone()).thenReturn(zone);
        when(businessService.findById(businessId)).thenReturn(business);

        Instant expectedStart = Instant.parse("2026-11-22T22:00:00Z");
        Instant expectedEnd = Instant.parse("2026-11-23T22:00:00Z");

        AppointmentsTodaySummaryProjection projection = mock(AppointmentsTodaySummaryProjection.class);
        when(projection.getTotal()).thenReturn(10L);
        when(projection.getConfirmed()).thenReturn(6L);
        when(projection.getPending()).thenReturn(3L);
        when(projection.getCancelled()).thenReturn(1L);

        when(appointmentRepository.getDailySummary(
                businessId,
                expectedStart,
                expectedEnd,
                AppointmentStatus.CONFIRMED,
                AppointmentStatus.UNAVAILABLE,
                AppointmentStatus.CANCELLED
        )).thenReturn(projection);

        // Act
        AppointmentsTodaySummaryDto result = appointmentService.getDailySummary(businessId, date);

        // Assert
        assertEquals(10, result.number());
        assertEquals(6, result.confirmed());
        assertEquals(3, result.pending());
        assertEquals(1, result.cancelled());

        verify(appointmentRepository).getDailySummary(
                businessId,
                expectedStart,
                expectedEnd,
                AppointmentStatus.CONFIRMED,
                AppointmentStatus.UNAVAILABLE,
                AppointmentStatus.CANCELLED
        );
    }

    @Test
    void getDailySummary_daylightSavingTransitionDay_calculates23HourWindow() {
        // Arrange: Europe/Bucharest springs forward on 2026-03-29 (03:00 -> 04:00)
        int businessId = 1;
        LocalDate dstStartDate = LocalDate.of(2026, 3, 29);
        ZoneId zone = ZoneId.of("Europe/Bucharest");

        Business business = mock(Business.class);
        when(business.getTimezone()).thenReturn(zone);
        when(businessService.findById(businessId)).thenReturn(business);

        Instant expectedStart = Instant.parse("2026-03-28T22:00:00Z");
        Instant expectedEnd = Instant.parse("2026-03-29T21:00:00Z"); // 23 hours later

        AppointmentsTodaySummaryProjection projection = mock(AppointmentsTodaySummaryProjection.class);
        when(appointmentRepository.getDailySummary(anyInt(), eq(expectedStart), eq(expectedEnd), any(), any(), any()))
                .thenReturn(projection);

        // Act
        appointmentService.getDailySummary(businessId, dstStartDate);

        // Assert
        verify(appointmentRepository).getDailySummary(
                businessId,
                expectedStart,
                expectedEnd,
                AppointmentStatus.CONFIRMED,
                AppointmentStatus.UNAVAILABLE,
                AppointmentStatus.CANCELLED
        );
    }

    @Test
    void getDailySummary_countExceedsIntegerMax_throwsArithmeticException() {
        // Arrange
        int businessId = 1;
        LocalDate date = LocalDate.of(2026, 11, 23);

        Business business = mock(Business.class);
        when(business.getTimezone()).thenReturn(ZoneId.of("UTC"));
        when(businessService.findById(businessId)).thenReturn(business);

        AppointmentsTodaySummaryProjection projection = mock(AppointmentsTodaySummaryProjection.class);
        when(projection.getTotal()).thenReturn((long) Integer.MAX_VALUE + 1);

        when(appointmentRepository.getDailySummary(anyInt(), any(), any(), any(), any(), any()))
                .thenReturn(projection);

        // Act & Assert
        assertThrows(ArithmeticException.class, () -> appointmentService.getDailySummary(businessId, date));
    }
}