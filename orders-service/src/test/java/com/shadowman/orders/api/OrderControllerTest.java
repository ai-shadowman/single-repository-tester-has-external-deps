package com.shadowman.orders.api;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shadowman.inventory.client.InventoryUnavailableException;
import com.shadowman.orders.domain.Order;
import com.shadowman.orders.domain.OrderItem;
import com.shadowman.orders.service.InsufficientStockException;
import com.shadowman.orders.service.OrderNotFoundException;
import com.shadowman.orders.service.OrderService;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import java.util.List;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@RunWith(SpringRunner.class)
@WebMvcTest(OrderController.class)
public class OrderControllerTest {

    private static final String VALID =
            "{\"customerId\":\"c-1\",\"items\":[{\"sku\":\"SKU-1001\",\"quantity\":2,\"unitPriceCents\":500}]}";

    @Autowired
    private MockMvc mvc;

    @MockBean
    private OrderService service;

    @Test
    public void createsOrder() throws Exception {
        when(service.placeOrder(eq("c-1"), anyList())).thenReturn(order());

        postOrder(VALID)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/orders/o-1"))
                .andExpect(jsonPath("$.id").value("o-1"))
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.totalCents").value(1000))
                .andExpect(jsonPath("$.items[0].sku").value("SKU-1001"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<OrderItem>> items = ArgumentCaptor.forClass(List.class);
        verify(service).placeOrder(eq("c-1"), items.capture());
        OrderItem item = items.getValue().get(0);
        assertEquals("SKU-1001", item.getSku());
        assertEquals(2, item.getQuantity());
        assertEquals(500, item.getUnitPriceCents());
    }

    @Test
    public void rejectsEmptyItems() throws Exception {
        assertRejected("{\"customerId\":\"c-1\",\"items\":[]}", "items");
    }

    @Test
    public void rejectsQuantityZero() throws Exception {
        assertRejected(oneItem("SKU-1001", 0, 500), "items[0].quantity");
    }

    @Test
    public void rejectsBlankSku() throws Exception {
        assertRejected(oneItem(" ", 1, 500), "items[0].sku");
    }

    @Test
    public void rejectsNegativePrice() throws Exception {
        assertRejected(oneItem("SKU-1001", 1, -1), "items[0].unitPriceCents");
    }

    @Test
    public void getsOrder() throws Exception {
        when(service.getOrder("o-1")).thenReturn(order());

        mvc.perform(get("/orders/o-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value("c-1"));
    }

    @Test
    public void cancelsOrder() throws Exception {
        Order order = order();
        order.cancel();
        when(service.cancelOrder("o-1")).thenReturn(order);

        mvc.perform(post("/orders/o-1/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    public void unknownOrderIs404() throws Exception {
        when(service.getOrder("o-9")).thenThrow(new OrderNotFoundException("o-9"));

        mvc.perform(get("/orders/o-9")).andExpect(status().isNotFound());
    }

    @Test
    public void insufficientStockIs409() throws Exception {
        when(service.placeOrder(any(), anyList()))
                .thenThrow(new InsufficientStockException("SKU-1001", "only 1 available"));

        postOrder(VALID)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.sku").value("SKU-1001"));
    }

    @Test
    public void inventoryDownIs503() throws Exception {
        when(service.placeOrder(any(), anyList())).thenThrow(new InventoryUnavailableException(
                "inventory service unavailable: UNAVAILABLE", new StatusRuntimeException(Status.UNAVAILABLE)));

        postOrder(VALID).andExpect(status().isServiceUnavailable());
    }

    private void assertRejected(String body, String field) throws Exception {
        postOrder(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['" + field + "']").exists());
        verifyNoInteractions(service);
    }

    private ResultActions postOrder(String body) throws Exception {
        return mvc.perform(post("/orders").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String oneItem(String sku, int quantity, long unitPriceCents) {
        return "{\"customerId\":\"c-1\",\"items\":[{\"sku\":\"" + sku + "\",\"quantity\":" + quantity
                + ",\"unitPriceCents\":" + unitPriceCents + "}]}";
    }

    private static Order order() {
        return new Order("o-1", "c-1", List.of(new OrderItem("SKU-1001", 2, 500)), List.of("r1"),
                DateTime.now(DateTimeZone.UTC));
    }
}
