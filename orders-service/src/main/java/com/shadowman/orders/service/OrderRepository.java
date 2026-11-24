package com.shadowman.orders.service;

import com.shadowman.orders.domain.Order;
import java.util.Optional;

public interface OrderRepository {

    void save(Order order);

    Optional<Order> findById(String id);
}
