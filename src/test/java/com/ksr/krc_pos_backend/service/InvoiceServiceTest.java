package com.ksr.krc_pos_backend.service;

import com.ksr.krc_pos_backend.exception.BadRequestException;
import com.ksr.krc_pos_backend.model.*;
import com.ksr.krc_pos_backend.model.enums.OrderStatus;
import com.ksr.krc_pos_backend.repo.*;
import com.ksr.krc_pos_backend.util.PdfResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {

    @Mock
    private InvoiceRepo invoiceRepo;
    @Mock
    private OrderRepo orderRepo;
    @Mock
    private OrderItemRepo orderItemRepo;
    @Mock
    private CustomerRepo customerRepo;
    @Mock
    private PaymentRepo paymentRepo;
    @Mock
    private PaymentAllocationRepo allocationRepo;
    @Mock
    private AllocationService allocationService;
    @Mock
    private PdfService pdfService;

    private InvoiceService invoiceService;

    private UUID orderUuid;
    private Customer customer;
    private Order order;

    @BeforeEach
    void setUp() {
        invoiceService = new InvoiceService(invoiceRepo, orderRepo, orderItemRepo, customerRepo,
                paymentRepo, allocationRepo, allocationService, pdfService);

        orderUuid = UUID.randomUUID();
        customer = Customer.builder()
                .name("Jane")
                .phone("0771234567")
                .walletBalance(0.0)
                .build();

        OrderItem item = OrderItem.builder()
                .quantity(2)
                .unitPrice(500.0)
                .build();

        order = Order.builder()
                .orderNo("ORD-0001")
                .status(OrderStatus.PENDING)
                .customer(customer)
                .orderItems(List.of(item))
                .build();
    }

    @Test
    void throwsWhenDiscountIsNegative() {
        when(orderRepo.findByUuid(orderUuid)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> invoiceService.createInvoice(orderUuid, -1.0))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Discount cannot be negative");
    }

    @Test
    void throwsWhenDiscountIsNull() {
        when(orderRepo.findByUuid(orderUuid)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> invoiceService.createInvoice(orderUuid, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Discount cannot be negative");
    }

    @Test
    void throwsWhenDiscountExceedsOrderTotal() {
        when(orderRepo.findByUuid(orderUuid)).thenReturn(Optional.of(order));

        // order total is 2 * 500 = 1000
        assertThatThrownBy(() -> invoiceService.createInvoice(orderUuid, 1500.0))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Discount cannot exceed order total");
    }

    @Test
    void throwsWhenOrderAlreadyInvoiced() {
        order.setInvoice(Invoice.builder().invNumber("INV-0001").build());
        when(orderRepo.findByUuid(orderUuid)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> invoiceService.createInvoice(orderUuid, 0.0))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Invoice already exists for this order");
    }

    @Test
    void throwsWhenOrderIsCancelled() {
        order.setStatus(OrderStatus.CANCELLED);
        when(orderRepo.findByUuid(orderUuid)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> invoiceService.createInvoice(orderUuid, 0.0))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Cannot invoice a cancelled order");
    }

    @Test
    void validDiscountCreatesInvoiceWithCorrectNetTotal() throws Exception {
        when(orderRepo.findByUuid(orderUuid)).thenReturn(Optional.of(order));
        when(invoiceRepo.count()).thenReturn(0L);
        when(invoiceRepo.save(any(Invoice.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(customerRepo.findByPhoneForUpdate(customer.getPhone())).thenReturn(Optional.of(customer));
        when(invoiceRepo.findByUuid(any())).thenReturn(Optional.of(
                Invoice.builder().invNumber("INV-0001").order(order).netTotal(900.0).build()));
        when(orderItemRepo.findByOrder(any())).thenReturn(order.getOrderItems());
        when(allocationRepo.sumAllocatedByInvoice(any())).thenReturn(0.0);
        when(pdfService.generateInvoicePdf(any(), any(), any(), any()))
                .thenReturn(new PdfResponse("invoice.pdf", new byte[0]));

        PdfResponse response = invoiceService.createInvoice(orderUuid, 100.0);

        assertThat(response).isNotNull();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);

        verify(invoiceRepo).save(argThat(invoice ->
                invoice.getTotal() == 1000.0 &&
                        invoice.getDiscount() == 100.0 &&
                        invoice.getNetTotal() == 900.0));
    }

    @Test
    void walletBalanceIsUsedToPartiallyPayNewInvoice() throws Exception {
        customer.setWalletBalance(300.0);

        when(orderRepo.findByUuid(orderUuid)).thenReturn(Optional.of(order));
        when(invoiceRepo.count()).thenReturn(0L);
        when(invoiceRepo.save(any(Invoice.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(customerRepo.findByPhoneForUpdate(customer.getPhone())).thenReturn(Optional.of(customer));
        when(paymentRepo.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(allocationService.applyToInvoice(any(), any(), eq(300.0))).thenReturn(300.0);
        when(invoiceRepo.findByUuid(any())).thenReturn(Optional.of(
                Invoice.builder().invNumber("INV-0001").order(order).netTotal(1000.0).build()));
        when(orderItemRepo.findByOrder(any())).thenReturn(order.getOrderItems());
        when(allocationRepo.sumAllocatedByInvoice(any())).thenReturn(300.0);
        when(pdfService.generateInvoicePdf(any(), any(), any(), any()))
                .thenReturn(new PdfResponse("invoice.pdf", new byte[0]));

        invoiceService.createInvoice(orderUuid, 0.0);

        // the whole 300 wallet balance should have been used, leaving 0
        assertThat(customer.getWalletBalance()).isEqualTo(0.0);
        verify(allocationService).applyToInvoice(any(), any(), eq(300.0));
    }
}
