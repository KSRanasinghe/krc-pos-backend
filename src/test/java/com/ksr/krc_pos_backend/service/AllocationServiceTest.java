package com.ksr.krc_pos_backend.service;

import com.ksr.krc_pos_backend.model.Customer;
import com.ksr.krc_pos_backend.model.Invoice;
import com.ksr.krc_pos_backend.model.Payment;
import com.ksr.krc_pos_backend.model.enums.InvoiceStatus;
import com.ksr.krc_pos_backend.repo.InvoiceRepo;
import com.ksr.krc_pos_backend.repo.PaymentAllocationRepo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AllocationServiceTest {

    @Mock
    private PaymentAllocationRepo allocationRepo;
    @Mock
    private InvoiceRepo invoiceRepo;

    private AllocationService allocationService;

    @BeforeEach
    void setUp() {
        allocationService = new AllocationService(allocationRepo, invoiceRepo);
    }

    @Test
    void partialPaymentLeavesInvoicePartial() {
        Invoice invoice = Invoice.builder().netTotal(1000.0).build();
        Payment payment = Payment.builder().amount(400.0).build();
        when(allocationRepo.sumAllocatedByInvoice(invoice)).thenReturn(0.0);

        Double used = allocationService.applyToInvoice(payment, invoice, 400.0);

        assertThat(used).isEqualTo(400.0);
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PARTIAL);
    }

    @Test
    void fullPaymentMarksInvoicePaid() {
        Invoice invoice = Invoice.builder().netTotal(1000.0).build();
        Payment payment = Payment.builder().amount(1000.0).build();
        when(allocationRepo.sumAllocatedByInvoice(invoice)).thenReturn(0.0);

        Double used = allocationService.applyToInvoice(payment, invoice, 1000.0);

        assertThat(used).isEqualTo(1000.0);
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);
    }

    @Test
    void overpaymentIsClampedToWhatIsActuallyDue() {
        Invoice invoice = Invoice.builder().netTotal(1000.0).build();
        Payment payment = Payment.builder().amount(1500.0).build();
        when(allocationRepo.sumAllocatedByInvoice(invoice)).thenReturn(0.0);

        // customer is handing over 1500, but the invoice only needs 1000
        Double used = allocationService.applyToInvoice(payment, invoice, 1500.0);

        assertThat(used).isEqualTo(1000.0);
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);
    }

    @Test
    void secondPartialPaymentAccountsForWhatWasAlreadyPaid() {
        Invoice invoice = Invoice.builder().netTotal(1000.0).build();
        Payment payment = Payment.builder().amount(600.0).build();
        // 400 was already allocated earlier
        when(allocationRepo.sumAllocatedByInvoice(invoice)).thenReturn(400.0);

        Double used = allocationService.applyToInvoice(payment, invoice, 600.0);

        assertThat(used).isEqualTo(600.0);
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);
    }

    @Test
    void calculateTotalDueSumsRemainingBalanceAcrossInvoices() {
        Customer customer = Customer.builder().phone("0771234567").build();
        Invoice invoiceA = Invoice.builder().netTotal(1000.0).build();
        Invoice invoiceB = Invoice.builder().netTotal(500.0).build();

        when(invoiceRepo.findByCustomerAndStatusInOrderByCreatedAtAsc(
                any(), any())).thenReturn(List.of(invoiceA, invoiceB));
        when(allocationRepo.sumAllocatedByInvoice(invoiceA)).thenReturn(200.0);
        when(allocationRepo.sumAllocatedByInvoice(invoiceB)).thenReturn(0.0);

        Double totalDue = allocationService.calculateTotalDue(customer);

        // (1000 - 200) + (500 - 0) = 1300
        assertThat(totalDue).isEqualTo(1300.0);
    }
}
