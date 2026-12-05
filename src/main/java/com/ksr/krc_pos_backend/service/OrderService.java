package com.ksr.krc_pos_backend.service;

import com.ksr.krc_pos_backend.dto.*;
import com.ksr.krc_pos_backend.exception.BadRequestException;
import com.ksr.krc_pos_backend.exception.ResourceNotFoundException;
import com.ksr.krc_pos_backend.model.Customer;
import com.ksr.krc_pos_backend.model.Order;
import com.ksr.krc_pos_backend.model.OrderItem;
import com.ksr.krc_pos_backend.model.TaskVariant;
import com.ksr.krc_pos_backend.model.enums.OrderStatus;
import com.ksr.krc_pos_backend.repo.CustomerRepo;
import com.ksr.krc_pos_backend.repo.OrderItemRepo;
import com.ksr.krc_pos_backend.repo.OrderRepo;
import com.ksr.krc_pos_backend.repo.TaskVariantsRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final CustomerRepo customerRepo;
    private final CustomerService customerService;
    private final OrderRepo orderRepo;
    private final OrderItemRepo orderItemRepo;
    private final TaskVariantsRepo variantsRepo;
    private final AllocationService allocationService;

    @Transactional
    public OrderSummaryDto createOrder(OrderRequestDto orderReqDto) {
        //1. find customer, if not save a new one
        Customer customer = customerRepo.findByPhone(orderReqDto.getCustomer().getPhone())
                .orElseGet(() -> customerService.createCustomer(orderReqDto.getCustomer()));

        //2. generate order no
        long count = orderRepo.count() + 1;
        String orderNumber = String.format("ORD-%04d", count);

        //3. save new order
        Order order = Order.builder()
                .orderNo(orderNumber)
                .customer(customer).build();
        Order savedOrder = orderRepo.save(order);

        //4. iterating the item list and saving each item to db
        List<OrderItem> orderItems = orderReqDto.getOrderItems()
                .stream()
                .map(itemDto -> {
                    //get the matching variant
                    TaskVariant variant = variantsRepo.findByUuid(itemDto.getVariantUuid())
                            .orElseThrow(() -> new ResourceNotFoundException("Variant not found"));

                    return OrderItem.builder()
                            .quantity(itemDto.getQuantity())
                            .unitPrice(variant.getPrice())
                            .taskVariant(variant)
                            .order(savedOrder)
                            .build();
                })
                .toList();

        orderItemRepo.saveAll(orderItems);

        log.info("Created order {} with {} item(s) for customer {}",
                orderNumber, orderItems.size(), customer.getPhone());

        return getOrderSummaryDto(savedOrder);
    }

    public Page<OrderSummaryDto> getAllOrders(OrderStatus status, String orderNo, String phone, Pageable pageable) {
        String formattedOrderNo = orderNo != null ? "ORD-" + orderNo : null;
        return orderRepo.findByFilters(status, formattedOrderNo, phone, pageable)
                .map(this::getOrderSummaryDto);
    }

    public OrderDetailedDto getOrder(UUID uuid) {
        Order order = orderRepo.findByUuid(uuid)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));

        List<OrderItemResDto> orderItems = order.getOrderItems()
                .stream()
                .map(item -> OrderItemResDto.builder()
                        .uuid(item.getUuid())
                        .quantity(item.getQuantity())
                        .unitPrice(item.getUnitPrice())
                        .taskName(item.getTaskVariant().getDesignTask().getName())
                        .variantLabel(item.getTaskVariant().getLabel())
                        .build())
                .toList();

        return OrderDetailedDto.builder()
                .order(getOrderSummaryDto(order))
                .orderItems(orderItems)
                .build();
    }

    public OrderSummaryDto cancelOrder(UUID uuid) {
        Order order = orderRepo.findByUuid(uuid)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));

        if (order.getStatus() == OrderStatus.COMPLETED) {
            throw new BadRequestException("Cannot cancel a completed order");
        }

        order.setStatus(OrderStatus.CANCELLED);
        order.setUpdatedAt(LocalDateTime.now());
        Order savedOrder = orderRepo.save(order);

        log.info("Cancelled order {}", order.getOrderNo());

        return getOrderSummaryDto(savedOrder);
    }

    public void deleteOrderItem(UUID uuid) {
        OrderItem item = orderItemRepo.findByUuid(uuid)
                .orElseThrow(() -> new ResourceNotFoundException("Item not found"));

        orderItemRepo.delete(item);

        log.info("Deleted order item {} from order {}", uuid, item.getOrder().getOrderNo());
    }

    @Transactional
    public OrderSummaryDto addNewItems(UUID uuid, List<OrderItemReqDto> items) {
        Order order = orderRepo.findByUuid(uuid)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));

        for (OrderItemReqDto itemDto: items){
            //get the matching variant
            TaskVariant variant = variantsRepo.findByUuid(itemDto.getVariantUuid())
                    .orElseThrow(() -> new ResourceNotFoundException("Variant not found"));

            //check is existing item
            Optional<OrderItem> existingItem = orderItemRepo.findByOrderAndTaskVariant(order, variant);

            if(existingItem.isPresent()){
                OrderItem item = existingItem.get();
                item.setQuantity(item.getQuantity() + itemDto.getQuantity());
                orderItemRepo.save(item);
            }else{
                OrderItem newItem = OrderItem
                        .builder()
                        .order(order)
                        .taskVariant(variant)
                        .quantity(itemDto.getQuantity())
                        .unitPrice(variant.getPrice())
                        .build();
                orderItemRepo.save(newItem);
            }
        }

        order.setUpdatedAt(LocalDateTime.now());
        Order savedOrder = orderRepo.save(order);

        log.info("Added {} item(s) to order {}", items.size(), order.getOrderNo());

        return getOrderSummaryDto(savedOrder);
    }

    private OrderSummaryDto getOrderSummaryDto(Order order) {
        return OrderSummaryDto.builder()
                .uuid(order.getUuid())
                .orderNo(order.getOrderNo())
                .status(order.getStatus())
                .customer(CustomerResDto.builder()
                        .uuid(order.getCustomer().getUuid())
                        .name(order.getCustomer().getName())
                        .phone(order.getCustomer().getPhone())
                        .note(order.getCustomer().getNote())
                        .walletBalance(order.getCustomer().getWalletBalance())
                        .due(allocationService.calculateTotalDue(order.getCustomer()))
                        .build())
                .invoiceNo(order.getInvoice() != null ? order.getInvoice().getInvNumber() : null)
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }
}
