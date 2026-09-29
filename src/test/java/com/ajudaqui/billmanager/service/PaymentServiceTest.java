package com.ajudaqui.billmanager.service;

import static java.time.LocalDate.now;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import com.ajudaqui.billmanager.config.serucity.JwtUtils;
import com.ajudaqui.billmanager.entity.Category;
import com.ajudaqui.billmanager.entity.Payment;
import com.ajudaqui.billmanager.entity.Users;
import com.ajudaqui.billmanager.exception.MsgException;
import com.ajudaqui.billmanager.repository.PaymentsRepository;
import com.ajudaqui.billmanager.service.vo.PayamentDto;
import com.ajudaqui.billmanager.service.vo.Sumary;
import com.ajudaqui.billmanager.utils.StatusBoleto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.springframework.test.context.junit.jupiter.SpringExtension;

@ExtendWith(SpringExtension.class)
public class PaymentServiceTest {

  @InjectMocks
  private PaymentService paymentService;
  @Mock
  private PaymentsRepository paymentsRepository;
  @Mock
  private UsersService usersService;
  @Mock
  private JwtUtils jwtUtils;
  @Mock
  private CategoryService categoryService;
  @Captor
  private ArgumentCaptor<Payment> paymentCaptor;

  // ─── boletosRecorrentes ───────────────────────────────────────────────────────

  @Test
  @DisplayName("Deve regsitrar uma vez com o recorrente")
  public void mustRegisterOnceWithTheApplicant() {
    PayamentDto paymentDto = new PayamentDto();
    paymentDto.setDue_date(LocalDate.now());
    Long repeticao = 1L;

    String accessToken = "";
    Users user = new Users();
    when(usersService.findByAccessToken(accessToken)).thenReturn(user);

    List<Payment> response = paymentService.boletosRecorrentes(paymentDto, repeticao, accessToken);

    verify(paymentsRepository, times(repeticao.intValue())).save(paymentCaptor.capture());
    List<Payment> capturedPayments = paymentCaptor.getAllValues();

    assertEquals(repeticao, capturedPayments.size());
    assertEquals(paymentDto.getDue_date(), capturedPayments.get(0).getDueDate());
    assertEquals(paymentDto.getDue_date().plusMonths(repeticao - 1),
        capturedPayments.get(capturedPayments.size() - 1).getDueDate());
    assertEquals(repeticao, response.size());
  }

  @Test
  @DisplayName("Deve regsitrar multiplos pagamentos para meses futuro")
  public void shouldRegisterMultipleàymentsForFutureMonths() {
    PayamentDto paymentDto = new PayamentDto();
    paymentDto.setDescription("test boleto");
    paymentDto.setValue(new BigDecimal(23.4));
    paymentDto.setDue_date(LocalDate.now());
    Long repeticao = 7L;

    String accessToken = "";
    Users user = new Users();
    when(usersService.findByAccessToken(accessToken)).thenReturn(user);

    List<Payment> response = paymentService.boletosRecorrentes(paymentDto, repeticao, accessToken);

    verify(paymentsRepository, times(repeticao.intValue())).save(paymentCaptor.capture());
    List<Payment> capturedPayments = paymentCaptor.getAllValues();

    assertEquals("test boleto", paymentCaptor.getValue().getDescription());
    assertEquals("23.40", paymentCaptor.getValue().getValue().toString());
    assertEquals(repeticao, capturedPayments.size());
    assertEquals(paymentDto.getDue_date(), capturedPayments.get(0).getDueDate());
    assertEquals(paymentDto.getDue_date().plusMonths(repeticao - 1),
        capturedPayments.get(capturedPayments.size() - 1).getDueDate());
    assertEquals(repeticao, response.size());
  }

  // ─── register ────────────────────────────────────────────────────────────────

  @Test
  @DisplayName("Deve lançar uma exception se pagamento já tiver sido registrado")
  public void shouldThrowAnExceptionIfPaymentHasAlreadyRegistered() {
    PayamentDto paymentDto = new PayamentDto();
    paymentDto.setDescription("test boleto");
    paymentDto.setValue(new BigDecimal(23.4));
    paymentDto.setDue_date(now());

    String accessToken = "";
    Users user = new Users();

    when(usersService.findByAccessToken(accessToken)).thenReturn(user);
    Payment payment = paymentDto.toDatabase(user);
    payment.setUser(user);
    payment.setDueDate(now());
    when(paymentsRepository.findPayaments(any(), any(), any())).thenReturn(Arrays.asList(payment));

    MsgException message = assertThrows(MsgException.class,
        () -> paymentService.register(paymentDto, accessToken));
    assertEquals("pagamento já cadastrado", message.getMessage());
  }

  @Test
  @DisplayName("Deve registrar um pagamento")
  public void mustRegisterPayment() {
    PayamentDto paymentDto = new PayamentDto();
    paymentDto.setDescription("test boleto");
    paymentDto.setValue(new BigDecimal(23.4));
    paymentDto.setDue_date(LocalDate.now());

    String accessToken = "";
    Users user = new Users();

    when(usersService.findByAccessToken(accessToken)).thenReturn(user);
    paymentService.register(paymentDto, accessToken);

    verify(paymentsRepository).save(paymentCaptor.capture());
    assertEquals("test boleto", paymentCaptor.getValue().getDescription());
    assertEquals("23.40", paymentCaptor.getValue().getValue().toString());
  }

  // ─── sumary ──────────────────────────────────────────────────────────────────

  @Test
  @DisplayName("Deee computar o resumo")
  public void shouldComputeTheSummary() {
    LocalDate start = LocalDate.now();
    LocalDate finsh = start.plusDays(30);
    String accessToken = "";
    Users user = new Users();
    List<Payment> listPayments = listPayments();
    listPayments.get(1).setStatus(StatusBoleto.VENCIDO);
    listPayments.get(2).setValue(new BigDecimal("100.00"));
    listPayments.get(2).setStatus(StatusBoleto.PAGO);

    when(usersService.findByAccessToken(accessToken)).thenReturn(user);
    when(paymentService.periodTime(accessToken, "", start, finsh, "")).thenReturn(listPayments);

    Sumary response = paymentService.sumary(accessToken, start, finsh);

    assertEquals("120.20", response.getTotalDue().toString());
    assertEquals("100.00", response.getAmountPaid().toString());
    assertEquals("20.20", response.getRemaining().toString());
  }

  @Test
  @DisplayName("Deve trazer o total das categorias")
  public void mustComputerTheSumayByCategory() {
    LocalDate start = LocalDate.now();
    LocalDate finsh = start.plusDays(30);
    String accessToken = "";

    when(usersService.findByAccessToken(accessToken)).thenReturn(new Users());
    when(paymentService.periodTime(accessToken, "", start, finsh, "")).thenReturn(listPayments());

    Map<String, BigDecimal> response = paymentService.sumaryCategory(accessToken, start, finsh);
    assertEquals(2, response.size());
    assertEquals("20.20", response.get("casa").toString());
  }

  @Test
  @DisplayName("Deve trazer montante pago vazio se nenhuma conta tiver sido paga")
  public void mustBringZeroAmoundPaidIfNoBillHasBeenPaid() {
    LocalDate start = LocalDate.now();
    LocalDate finsh = start.plusDays(30);
    String accessToken = "";
    Users user = new Users();
    List<Payment> listPayments = listPayments();
    listPayments.get(1).setStatus(StatusBoleto.VENCIDO);
    listPayments.get(2).setValue(new BigDecimal("100.00"));
    listPayments.get(2).setStatus(StatusBoleto.EM_DIAS);

    when(usersService.findByAccessToken(accessToken)).thenReturn(user);
    when(paymentService.periodTime(accessToken, "", start, finsh, "")).thenReturn(listPayments);

    Sumary response = paymentService.sumary(accessToken, start, finsh);

    assertEquals("120.20", response.getTotalDue().toString());
    assertEquals("0.00", response.getAmountPaid().toString());
    assertEquals("120.20", response.getRemaining().toString());
  }

  @Test
  @DisplayName("Deve trazer restante vazio se todas as contas tiverem sido paga")
  public void mustBringAnZeroRemainingIfAllBillHaveBeenPaid() {
    LocalDate start = LocalDate.now();
    LocalDate finsh = start.plusDays(30);
    String accessToken = "";
    Users user = new Users();
    List<Payment> listPayments = listPayments();
    listPayments.get(0).setStatus(StatusBoleto.PAGO);
    listPayments.get(1).setStatus(StatusBoleto.PAGO);
    listPayments.get(2).setStatus(StatusBoleto.PAGO);

    when(usersService.findByAccessToken(accessToken)).thenReturn(user);
    when(paymentService.periodTime(accessToken, "", start, finsh, "")).thenReturn(listPayments);

    Sumary response = paymentService.sumary(accessToken, start, finsh);

    assertEquals("30.30", response.getTotalDue().toString());
    assertEquals("30.30", response.getAmountPaid().toString());
    assertEquals("0.00", response.getRemaining().toString());
  }

  private List<Payment> listPayments() {
    Payment payment01 = new Payment();
    payment01.setDescription("test boleto");
    payment01.setValue(new BigDecimal(10.10));
    payment01.setCategory(new Category("casa"));
    payment01.setDueDate(LocalDate.now());
    payment01.setStatus(StatusBoleto.EM_DIAS);

    Payment payment02 = new Payment();
    payment02.setDescription("test boleto");
    payment02.setCategory(new Category("casa"));
    payment02.setValue(new BigDecimal(10.10));
    payment02.setDueDate(LocalDate.now());
    payment02.setStatus(StatusBoleto.EM_DIAS);

    Payment payment03 = new Payment();
    payment03.setDescription("test boleto");
    payment03.setValue(new BigDecimal(10.10));
    payment03.setDueDate(LocalDate.now());
    payment03.setCategory(new Category("estudo"));
    payment03.setStatus(StatusBoleto.EM_DIAS);

    List<Payment> listPayments = new ArrayList<>();
    listPayments.add(payment02);
    listPayments.add(payment03);
    listPayments.add(payment01);
    return listPayments;
  }

  // ─── fix: boletosRecorrentes com categoria null ────────────────────────────

  @Test
  @DisplayName("Deve registrar boletos recorrentes sem categoria sem lançar exceção (fix)")
  public void mustRegisterRecurringBillsWithNullCategoryWithoutException() {
    PayamentDto paymentDto = new PayamentDto();
    paymentDto.setDue_date(LocalDate.now());
    paymentDto.setCategory(null);

    String accessToken = "";
    Users user = new Users();
    when(usersService.findByAccessToken(accessToken)).thenReturn(user);
    when(paymentsRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

    List<Payment> result = paymentService.boletosRecorrentes(paymentDto, 2L, accessToken);

    assertEquals(2, result.size());
    assertNull(result.get(0).getCategory());
    verify(categoryService, never()).findByNameOrRegister(any(), any());
  }

  @Test
  @DisplayName("Deve vincular categoria aos boletos recorrentes quando informada (fix)")
  public void mustAttachCategoryToRecurringBillsWhenProvided() {
    String accessToken = "token-123";
    Users user = new Users(accessToken);
    Category category = new Category("moradia", user);

    PayamentDto paymentDto = new PayamentDto();
    paymentDto.setDue_date(LocalDate.now());
    paymentDto.setCategory("moradia");

    when(usersService.findByAccessToken(accessToken)).thenReturn(user);
    when(categoryService.findByNameOrRegister("moradia", user)).thenReturn(category);
    when(paymentsRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

    List<Payment> result = paymentService.boletosRecorrentes(paymentDto, 3L, accessToken);

    assertEquals(3, result.size());
    result.forEach(p -> assertEquals(category, p.getCategory()));
    verify(categoryService, times(1)).findByNameOrRegister("moradia", user);
  }

}
