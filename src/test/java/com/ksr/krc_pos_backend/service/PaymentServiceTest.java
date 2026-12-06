package com.ksr.krc_pos_backend.service;

import com.ksr.krc_pos_backend.dto.PaymentReqDto;
import com.ksr.krc_pos_backend.exception.BadRequestException;
import com.ksr.krc_pos_backend.model.Customer;
import com.ksr.krc_pos_backend.model.Invoice;
import com.ksr.krc_pos_backend.model.Payment;
import com.ksr.krc_pos_backend.model.enums.InvoiceStatus;
import com.ksr.krc_pos_backend.model.enums.PaymentMethod;
import com.ksr.krc_pos_backend.repo.CustomerRepo;
import com.ksr.krc_pos_backend.repo.InvoiceRepo;
import com.ksr.krc_pos_backend.repo.PaymentAllocationRepo;
import com.ksr.krc_pos_backend.repo.PaymentRepo;
import com.ksr.krc_pos_backend.util.PdfResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private CustomerRepo customerRepo;
    @Mock
    private PaymentRepo paymentRepo;
    @Mock
    private InvoiceRepo invoiceRepo;
    @Mock
    private AllocationService allocationService;
    @Mock
    private PaymentAllocationRepo allocationRepo;
    @Mock
    private PdfService pdfService;

    private PaymentService paymentService;

    private Customer customer;

    @BeforeEach
    void setUp() {
        paymentService = new PaymentService(customerRepo, paymentRepo, invoiceRepo,
                allocationService, allocationRepo, pdfService);

        customer = Customer.builder().phone("0771234567").walletBalance(0.0).build();
    }

    @Test
    void throwsWhenAmountIsNotPositive() {
        PaymentReqDto req = PaymentReqDto.builder()
                .phone("0771234567").amount(0.0).method(PaymentMethod.CASH).build();

        assertThatThrownBy(() -> paymentService.createPayment(req))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Invalid Payment Request");
    }

    @Test
    void throwsWhenMethodIsWalletDeduction() {
        PaymentReqDto req = PaymentReqDto.builder()
                .phone("0771234567").amount(100.0).method(PaymentMethod.WALLET_DEDUCTION).build();

        assertThatThrownBy(() -> paymentService.createPayment(req))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Invalid Payment Request");
    }

    @Test
    void throwsWhenCustomerHasNoDueAmount() {
        PaymentReqDto req = PaymentReqDto.builder()
                .phone("0771234567").amount(100.0).method(PaymentMethod.CASH).build();

        when(customerRepo.findByPhoneForUpdate("0771234567")).thenReturn(Optional.of(customer));
        when(allocationService.calculateTotalDue(customer)).thenReturn(0.0);

        assertThatThrownBy(() -> paymentService.createPayment(req))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("No due amount");
    }

    @Test
    void paymentIsAllocatedAcrossInvoicesOldestFirstThenLeftoverGoesToWallet() throws Exception {
        PaymentReqDto req = PaymentReqDto.builder()
                .phone("0771234567").amount(800.0).method(PaymentMethod.CASH).build();

        Invoice older = Invoice.builder().invNumber("INV-0001").netTotal(500.0).status(InvoiceStatus.UNPAID).build();
        Invoice newer = Invoice.builder().invNumber("INV-0002").netTotal(500.0).status(InvoiceStatus.UNPAID).build();

        when(customerRepo.findByPhoneForUpdate("0771234567")).thenReturn(Optional.of(customer));
        when(allocationService.calculateTotalDue(customer)).thenReturn(1000.0);
        when(paymentRepo.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(invoiceRepo.findByCustomerAndStatusInOrderByCreatedAtAsc(any(), any()))
                .thenReturn(List.of(older, newer));
        // first (oldest) invoice fully settled with 500, leaving 300
        when(allocationService.applyToInvoice(any(), eq(older), eq(800.0))).thenReturn(500.0);
        // remaining 300 applied to the second invoice, none of it is enough to fully pay it
        when(allocationService.applyToInvoice(any(), eq(newer), eq(300.0))).thenReturn(300.0);
        when(paymentRepo.findByUuid(any())).thenReturn(Optional.of(Payment.builder().customer(customer).build()));
        when(allocationRepo.findByPayment(any())).thenReturn(List.of());
        when(pdfService.generatePaymentPdf(any(), any()))
                .thenReturn(new PdfResponse("receipt.pdf", new byte[0]));

        paymentService.createPayment(req);

        // all 800 was allocated to invoices, nothing left for the wallet
        assertThat(customer.getWalletBalance()).isEqualTo(0.0);
    }

    @Test
    void leftoverMoneyAfterSettlingAllDueInvoicesGoesToWallet() throws Exception {
        PaymentReqDto req = PaymentReqDto.builder()
                .phone("0771234567").amount(700.0).method(PaymentMethod.CASH).build();

        Invoice invoice = Invoice.builder().invNumber("INV-0001").netTotal(500.0).status(InvoiceStatus.UNPAID).build();

        when(customerRepo.findByPhoneForUpdate("0771234567")).thenReturn(Optional.of(customer));
        when(allocationService.calculateTotalDue(customer)).thenReturn(500.0);
        when(paymentRepo.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(invoiceRepo.findByCustomerAndStatusInOrderByCreatedAtAsc(any(), any()))
                .thenReturn(List.of(invoice));
        when(allocationService.applyToInvoice(any(), eq(invoice), eq(700.0))).thenReturn(500.0);
        when(paymentRepo.findByUuid(any())).thenReturn(Optional.of(Payment.builder().customer(customer).build()));
        when(allocationRepo.findByPayment(any())).thenReturn(List.of());
        when(pdfService.generatePaymentPdf(any(), any()))
                .thenReturn(new PdfResponse("receipt.pdf", new byte[0]));

        paymentService.createPayment(req);

        // 700 paid, only 500 was owed, so 200 lands in the wallet
        assertThat(customer.getWalletBalance()).isEqualTo(200.0);
    }
}
