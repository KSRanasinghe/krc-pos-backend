package com.ksr.krc_pos_backend.service;

import com.ksr.krc_pos_backend.dto.InvoiceSummaryDto;
import com.ksr.krc_pos_backend.exception.BadRequestException;
import com.ksr.krc_pos_backend.exception.ResourceNotFoundException;
import com.ksr.krc_pos_backend.model.*;
import com.ksr.krc_pos_backend.model.enums.InvoiceStatus;
import com.ksr.krc_pos_backend.model.enums.OrderStatus;
import com.ksr.krc_pos_backend.model.enums.PaymentMethod;
import com.ksr.krc_pos_backend.repo.*;
import com.ksr.krc_pos_backend.util.PdfResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class InvoiceService {

    private final InvoiceRepo invoiceRepo;
    private final OrderRepo orderRepo;
    private final OrderItemRepo orderItemRepo;
    private final CustomerRepo customerRepo;
    private final PaymentRepo paymentRepo;
    private final PaymentAllocationRepo allocationRepo;
    private final AllocationService allocationService;
    private final PdfService pdfService;

    @Transactional(rollbackFor = Exception.class)
    public PdfResponse createInvoice(UUID orderUuid, Double discount) throws Exception {
        //1. find order
        Order order = orderRepo.findByUuid(orderUuid)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));

        if (order.getInvoice() != null) {
            throw new BadRequestException("Invoice already exists for this order");
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new BadRequestException("Cannot invoice a cancelled order");
        }

        //2. calculate total
        Double total = order.getOrderItems().stream()
                .mapToDouble(item -> item.getUnitPrice() * item.getQuantity())
                .sum();

        if (discount == null || discount < 0) {
            throw new BadRequestException("Discount cannot be negative");
        }
        if (discount > total) {
            throw new BadRequestException("Discount cannot exceed order total");
        }

        //3. Calculate net total
        Double netTotal = total - discount;

        //4. generate inv no
        long count = invoiceRepo.count() + 1;
        String invNumber = String.format("INV-%04d", count);

        Invoice invoice = invoiceRepo.save(
                Invoice.builder().
                        invNumber(invNumber)
                        .customer(order.getCustomer())
                        .order(order)
                        .total(total)
                        .discount(discount)
                        .netTotal(netTotal)
                        .build()
        );
        order.setStatus(OrderStatus.COMPLETED);
        order.setInvoice(invoice);
        orderRepo.save(order);

        log.info("Created invoice {} for order {} (net total {})", invNumber, order.getOrderNo(), netTotal);

        //5. find customer
        Customer customer = customerRepo
                .findByPhoneForUpdate(invoice.getCustomer().getPhone())
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));

        //6. check wallet
        double walletBalance = customer.getWalletBalance();
        if (walletBalance > 0.001) {
            //6a. get the amount to use
            double walletUsed = Math.min(walletBalance, invoice.getNetTotal());

            //6b. make a payment
            Payment payment = paymentRepo.save(
                    Payment.builder()
                            .customer(customer)
                            .amount(walletUsed)
                            .method(PaymentMethod.WALLET_DEDUCTION)
                            .build()
            );

            //6c. call allocation service
            walletUsed = allocationService
                    .applyToInvoice(payment, invoice, walletUsed);

            //6d. update wallet balance
            walletBalance = walletBalance - walletUsed;

            //6e. save customer
            customer.setWalletBalance(walletBalance);
            customerRepo.save(customer);

            log.info("Applied wallet credit {} to invoice {} for customer {}",
                    walletUsed, invoice.getInvNumber(), customer.getPhone());
        }

        //7. return pdf response
        return getInvoicePdf(invoice.getUuid());
    }

    private InvoiceSummaryDto mapToSummaryDto(Invoice invoice) {
        return InvoiceSummaryDto.builder()
                .uuid(invoice.getUuid())
                .invNo(invoice.getInvNumber())
                .orderNo(invoice.getOrder().getOrderNo())
                .customer(invoice.getCustomer().getName())
                .netTotal(invoice.getNetTotal())
                .paid(allocationRepo.sumAllocatedByInvoice(invoice))
                .status(invoice.getStatus())
                .createdAt(invoice.getCreatedAt())
                .updatedAt(invoice.getUpdatedAt())
                .build();
    }

    public Page<InvoiceSummaryDto> getAllInvoices(String invNo, String phone, InvoiceStatus status, Pageable pageable) {
        String formattedInvNo = invNo != null ? "INV-" + invNo : null;
        return invoiceRepo.findByFilters(formattedInvNo, phone, status, pageable)
                .map(this::mapToSummaryDto);
    }

    public PdfResponse getInvoicePdf(UUID uuid) throws Exception {
        Invoice invoice = invoiceRepo.findByUuid(uuid)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));

        List<OrderItem> orderItems = orderItemRepo.findByOrder(invoice.getOrder());

        Double paid = allocationRepo.sumAllocatedByInvoice(invoice);
        Double balanceDue = invoice.getNetTotal() - paid;

        return pdfService.generateInvoicePdf(invoice, orderItems, paid, balanceDue);
    }

    public InvoiceSummaryDto getInvoice(UUID uuid) throws Exception {
        Invoice invoice = invoiceRepo.findByUuid(uuid)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));

        return mapToSummaryDto(invoice);
    }
}
