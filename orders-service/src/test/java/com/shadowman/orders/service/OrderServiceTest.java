package com.shadowman.orders.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.shadowman.inventory.client.InventoryClient;
import com.shadowman.inventory.client.InventoryUnavailableException;
import com.shadowman.inventory.model.Reservation;
import com.shadowman.orders.domain.Order;
import com.shadowman.orders.domain.OrderItem;
import com.shadowman.orders.domain.OrderStatus;
import com.shadowman.orders.inventory.InventoryGateway;
import com.shadowman.orders.messaging.OrderEventPublisher;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import java.util.List;
import java.util.Optional;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.junit.Test;

public class OrderServiceTest {

    private static final List<OrderItem> ITEMS = List.of(
            new OrderItem("SKU-1001", 2, 500),
            new OrderItem("SKU-2001", 1, 299));

    private final InventoryClient client = mock(InventoryClient.class);
    private final OrderRepository repository = mock(OrderRepository.class);
    private final OrderEventPublisher publisher = mock(OrderEventPublisher.class);
    private final OrderService service = new OrderService(new InventoryGateway(client), repository, publisher);

    @Test
    public void placeOrderStoresPublishesOnceAndTotals() {
        when(client.reserve(anyString(), eq("SKU-1001"), eq(2))).thenReturn(new Reservation(true, "r1", ""));
        when(client.reserve(anyString(), eq("SKU-2001"), eq(1))).thenReturn(new Reservation(true, "r2", ""));

        Order order = service.placeOrder("c-1", ITEMS);

        assertEquals(2 * 500 + 299, order.getTotalCents());
        assertEquals(OrderStatus.PLACED, order.getStatus());
        assertEquals(List.of("r1", "r2"), order.getReservationIds());
        verify(repository).save(order);
        verify(publisher, times(1)).publishPlaced(order);
        verifyNoMoreInteractions(publisher);
    }

    @Test
    public void refusedSecondItemReleasesTheFirstAndStoresNothing() {
        when(client.reserve(anyString(), eq("SKU-1001"), eq(2))).thenReturn(new Reservation(true, "r1", ""));
        when(client.reserve(anyString(), eq("SKU-2001"), eq(1)))
                .thenReturn(new Reservation(false, "", "only 0 available"));

        InsufficientStockException e =
                assertThrows(InsufficientStockException.class, () -> service.placeOrder("c-1", ITEMS));

        assertEquals("SKU-2001", e.getSku());
        verify(client).release("r1");
        verify(repository, never()).save(any());
        verifyNoInteractions(publisher);
    }

    @Test
    public void unavailableInventoryPropagatesAndStoresNothing() {
        InventoryUnavailableException down = unavailable();
        when(client.reserve(anyString(), eq("SKU-1001"), eq(2))).thenThrow(down);

        assertSame(down, assertThrows(InventoryUnavailableException.class, () -> service.placeOrder("c-1", ITEMS)));

        verify(client, never()).release(anyString());
        verify(repository, never()).save(any());
        verifyNoInteractions(publisher);
    }

    @Test
    public void inventoryLostMidOrderStillReportsUnavailable() {
        InventoryUnavailableException down = unavailable();
        when(client.reserve(anyString(), eq("SKU-1001"), eq(2))).thenReturn(new Reservation(true, "r1", ""));
        when(client.reserve(anyString(), eq("SKU-2001"), eq(1))).thenThrow(down);
        when(client.release("r1")).thenThrow(unavailable());

        assertSame(down, assertThrows(InventoryUnavailableException.class, () -> service.placeOrder("c-1", ITEMS)));

        verify(client).release("r1");
        verify(repository, never()).save(any());
        verifyNoInteractions(publisher);
    }

    @Test
    public void cancelReleasesEveryReservationAndPublishes() {
        Order order = storedOrder();
        when(client.release(anyString())).thenReturn(true);

        Order cancelled = service.cancelOrder("o-1");

        assertEquals(OrderStatus.CANCELLED, cancelled.getStatus());
        verify(client).release("r1");
        verify(client).release("r2");
        verify(publisher).publishCancelled(order);
    }

    @Test
    public void secondCancelPublishesNothing() {
        Order order = storedOrder();
        when(client.release(anyString())).thenReturn(true);

        service.cancelOrder("o-1");
        Order again = service.cancelOrder("o-1");

        assertEquals(OrderStatus.CANCELLED, again.getStatus());
        verify(client, times(1)).release("r1");
        verify(client, times(1)).release("r2");
        verify(publisher, times(1)).publishCancelled(order);
        verifyNoMoreInteractions(publisher);
    }

    @Test
    public void unknownOrderIsNotFound() {
        when(repository.findById("o-9")).thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class, () -> service.getOrder("o-9"));
        assertThrows(OrderNotFoundException.class, () -> service.cancelOrder("o-9"));
    }

    private Order storedOrder() {
        Order order = new Order("o-1", "c-1", ITEMS, List.of("r1", "r2"), DateTime.now(DateTimeZone.UTC));
        when(repository.findById("o-1")).thenReturn(Optional.of(order));
        return order;
    }

    private static InventoryUnavailableException unavailable() {
        return new InventoryUnavailableException("inventory service unavailable: UNAVAILABLE",
                new StatusRuntimeException(Status.UNAVAILABLE));
    }
}
