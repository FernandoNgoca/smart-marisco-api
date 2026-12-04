package mz.com.sgp.services;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import mz.com.sgp.data.dto.StockAdjustmentDTO;
import mz.com.sgp.data.dto.StockDTO;
import mz.com.sgp.data.dto.StockMovementDTO;
import mz.com.sgp.model.AdjustmentReason;
import mz.com.sgp.model.MovementType;
import mz.com.sgp.model.StockEntity;
import mz.com.sgp.model.StockMovementEntity;
import mz.com.sgp.repository.StockMovementRepository;
import mz.com.sgp.repository.StockRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class StockAdjustmentTests {
    StockRepository stocks;
    StockMovementRepository movements;
    StockServices stockServices;
    StockMovementServices service;
    AuditService audit;

    @BeforeEach void setUp() {
        stocks = mock(StockRepository.class);
        movements = mock(StockMovementRepository.class);
        stockServices = mock(StockServices.class);
        service = new StockMovementServices();
        ReflectionTestUtils.setField(service, "stocks", stocks);
        ReflectionTestUtils.setField(service, "stockMovementRepository", movements);
        ReflectionTestUtils.setField(service, "stockServices", stockServices);
        audit = mock(AuditService.class);
        ReflectionTestUtils.setField(service, "audit", audit);
        when(movements.save(any())).thenAnswer(call -> call.getArgument(0));
        var stock = new StockEntity();
        stock.setId(1L);
        stock.setProductId(7L);
        stock.setQuantity(new BigDecimal("10.000"));
        when(stocks.lockById(1L)).thenReturn(Optional.of(stock));
    }

    @Test void breakageLeavesAsExitWithReasonAndNote() {
        service.adjust(new StockAdjustmentDTO(1L, AdjustmentReason.BREAKAGE, new BigDecimal("2.5"), null, "  descongelou  "));
        var saved = savedMovement();
        assertEquals(MovementType.EXIT, saved.getType());
        assertEquals(0, new BigDecimal("2.5").compareTo(saved.getQuantity()));
        assertEquals(AdjustmentReason.BREAKAGE, saved.getReason());
        assertEquals("Quebra de peso / descongelamento — descongelou", saved.getDescription());
        assertEquals(0, new BigDecimal("7.5").compareTo(savedBalance()));
        verify(audit).record(eq(mz.com.sgp.model.AuditAction.STOCK_ADJUSTED), eq("STOCK"), eq(1L), contains("Quebra de peso / descongelamento — descongelou · −2,5"));
    }

    @Test void countBelowStockBecomesExitAndAboveBecomesEntry() {
        service.adjust(new StockAdjustmentDTO(1L, AdjustmentReason.COUNT, null, new BigDecimal("8.250"), null));
        var exit = savedMovement();
        assertEquals(MovementType.EXIT, exit.getType());
        assertEquals(0, new BigDecimal("1.75").compareTo(exit.getQuantity()));
        assertEquals("Acerto de contagem", exit.getDescription());

        reset(movements);
        when(movements.save(any())).thenAnswer(call -> call.getArgument(0));
        service.adjust(new StockAdjustmentDTO(1L, AdjustmentReason.COUNT, null, new BigDecimal("12"), null));
        var entry = savedMovement();
        assertEquals(MovementType.ENTRY, entry.getType());
        assertEquals(0, new BigDecimal("2").compareTo(entry.getQuantity()));
    }

    @Test void countToZeroIsAllowed() {
        service.adjust(new StockAdjustmentDTO(1L, AdjustmentReason.COUNT, null, BigDecimal.ZERO, null));
        assertEquals(0, BigDecimal.ZERO.compareTo(savedBalance()));
    }

    @Test void rejectsInvalidAdjustmentsWithoutMovingStock() {
        assertStatus(400, new StockAdjustmentDTO(1L, null, BigDecimal.ONE, null, null));
        assertStatus(400, new StockAdjustmentDTO(1L, AdjustmentReason.COUNT, null, new BigDecimal("10"), null));
        assertStatus(409, new StockAdjustmentDTO(1L, AdjustmentReason.SPOILAGE, new BigDecimal("10.001"), null, null));
        assertStatus(400, new StockAdjustmentDTO(1L, AdjustmentReason.INTERNAL_USE, BigDecimal.ONE, null, "x".repeat(201)));
        assertThrows(RuntimeException.class, () -> service.adjust(new StockAdjustmentDTO(1L, AdjustmentReason.SPOILAGE, BigDecimal.ZERO, null, null)));
        assertThrows(RuntimeException.class, () -> service.adjust(new StockAdjustmentDTO(1L, AdjustmentReason.COUNT, null, new BigDecimal("-1"), null)));
        verify(movements, never()).save(any());
        verify(stockServices, never()).applyBalance(any());
    }

    @Test void manualMovementsAreEntriesOnly() {
        var exit = new StockMovementDTO();
        exit.setStockId(1L);
        exit.setType(MovementType.EXIT);
        exit.setQuantity(BigDecimal.ONE);
        var error = assertThrows(ResponseStatusException.class, () -> service.registerEntry(exit));
        assertEquals(400, error.getStatusCode().value());
        verify(movements, never()).save(any());

        var entry = new StockMovementDTO();
        entry.setStockId(1L);
        entry.setQuantity(new BigDecimal("3"));
        entry.setReason(AdjustmentReason.SPOILAGE);
        service.registerEntry(entry);
        var saved = savedMovement();
        assertEquals(MovementType.ENTRY, saved.getType());
        assertNull(saved.getReason());
        assertEquals("Entrada manual", saved.getDescription());
        assertEquals(0, new BigDecimal("13").compareTo(savedBalance()));
    }

    private void assertStatus(int status, StockAdjustmentDTO request) {
        var error = assertThrows(ResponseStatusException.class, () -> service.adjust(request));
        assertEquals(status, error.getStatusCode().value());
    }

    private StockMovementEntity savedMovement() {
        var captor = ArgumentCaptor.forClass(StockMovementEntity.class);
        verify(movements).save(captor.capture());
        return captor.getValue();
    }

    private BigDecimal savedBalance() {
        var captor = ArgumentCaptor.forClass(StockDTO.class);
        verify(stockServices, atLeastOnce()).applyBalance(captor.capture());
        return captor.getValue().getQuantity();
    }
}
