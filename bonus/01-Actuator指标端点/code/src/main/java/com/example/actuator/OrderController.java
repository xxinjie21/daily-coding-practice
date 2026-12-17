package com.example.actuator;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** HTTP 入口：只负责参数与编排，指标记录在 {@link OrderService}。 */
@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public String place(@RequestParam(defaultValue = "true") boolean success) {
        orderService.place(success);
        return success ? "created" : "failed";
    }
}
