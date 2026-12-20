package pu.fmi.modelrent.homework.hw2;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import pu.fmi.modelrent.exception.ModelRentException;
import pu.fmi.modelrent.external.PaymentDeclinedException;

import pu.fmi.modelrent.external.BillingService;
import pu.fmi.modelrent.external.NotificationService;
import pu.fmi.modelrent.model.Client;
import pu.fmi.modelrent.model.Job;
import pu.fmi.modelrent.model.enums.JobStatus;
import pu.fmi.modelrent.model.enums.Role;
import pu.fmi.modelrent.repository.ModelRepository;
import pu.fmi.modelrent.service.JobService;
import pu.fmi.modelrent.service.PriceCalculator;

/**
 * Домашна работа 2: Поддръжката на ModelRent.
 *
 * <p>Всички тестове от домашното се пишат в този клас. Полетата, анотациите, {@code @BeforeEach} и
 * помощните методи ги добавяте вие. Пример за тест към тикет: {@link TicketExampleTest}.
 */
class JobServiceTicketsTest {

  // ==================== Част 1. Тестът, на който никой не вярва ====================

  // 1а. Пуснете теста completeJobTest. Той се изпълнява 50 пъти, всички опити едновременно.
  //     Обяснете защо е бавен и защо понякога пада:
  //     напишете отговора като коментар над вашия тест от 1б.
	
	private BillingService billingService;
	private NotificationService notificationService;
	private JobService jobService;

	@BeforeEach
	void setUp() {
	    billingService = mock(BillingService.class);
	    notificationService = mock(NotificationService.class);

	    jobService = new JobService(
	            new ModelRepository(),
	            new PriceCalculator(),
	            notificationService,
	            billingService);
	}

  // Тестът е бавен, защото използва реалните реализации на BillingService и NotificationService. И в двата класа се използва
  //статичен метод Thread.sleep(), който временно преустановява изпълнението.
  // BillingService симулира плащане чрез забавяне от 1,5 секунди, а NotificationService симулира изпращане на имейли с забавяне от 2 секунди.
  // Общо забавянето при успешно изпълнение става 3,5 секунди.
  // Тестът е нестабилен, защото BillingService използва метод Random, като при 10% вероятност плащането се отказва и се хвърля изключение PaymentDeclinedException.
  // Това прави резултатите трудни за предвиждане.
  // При 50 изпълнения отчитаме 43 успешни и 7 неуспешни опита.
  // Можем да премахнем това забавяне като заменим BillingService и NotificationService с mock обекти чрез Mockito.
  //Тестът ще стане по-бърз и стабилен.

  // 1б. Вашият тест: бърз и винаги с един и същ резултат.
  //     Когато е готов, изтрийте completeJobTest.
  
  @Test
  void completeJobWithMocksTest() {
      Client ana = new Client("Ана", Role.STUDENT);

      Job job = jobService.submitJob(
              ana, "maritsa-small-1", 10_000);

      jobService.startJob(job.getId());
      jobService.completeJob(job.getId());

      assertThat(job.getStatus())
              .isEqualTo(JobStatus.COMPLETED);

      assertThat(job.getModel().isBusy())
              .isFalse();

      assertThat(ana.getUsedTokensThisMonth())
              .isEqualTo(10_000L);

      verify(billingService, times(1))
              .charge(ana, job.getPrice());

      verify(notificationService, times(1))
              .send(ana, "Job #1 completed");
  }
  

  // ==================== Част 2. Пощенската кутия: основателно или не? ====================

  // Тикет #101
  
@Test
void ticket101PaymentDeclined() {
   Client ana = spy(new Client("Ана", Role.STUDENT));

   Job job = jobService.submitJob(
           ana, "maritsa-small-1", 10_000);

   jobService.startJob(job.getId());

   doThrow(PaymentDeclinedException.class)
           .when(billingService)
           .charge(ana, job.getPrice());

   assertThatThrownBy(() -> jobService.completeJob(job.getId()))
           .isExactlyInstanceOf(ModelRentException.class)
           .hasMessage("Payment declined");

   assertThat(job.getStatus())
           .isEqualTo(JobStatus.RUNNING);

   assertThat(job.getModel().isBusy())
           .isTrue();

   assertThat(ana.getUsedTokensThisMonth())
           .isZero();

   verify(ana, never()).addUsedTokens(anyLong());

   verifyNoInteractions(notificationService);

   verify(billingService, times(1))
           .charge(ana, job.getPrice());
}

  // Тикет #102

@Test
void ticket102FreeJob() {
 Client maria = new Client("Мария", Role.PHD);

 Job job = jobService.submitJob(
         maria, "maritsa-small-1", 1);

 assertThat(job.getPrice())
         .isEqualByComparingTo("0.00");

 jobService.startJob(job.getId());
 jobService.completeJob(job.getId());

 verify(billingService, never())
         .charge(any(), any());

 assertThat(job.getStatus())
         .isEqualTo(JobStatus.COMPLETED);

 verify(notificationService, times(1))
         .send(maria, "Job #1 completed");
}

  // Тикет #103

@Test
void ticket103NotificationFailed() {
 Client georgi = new Client("Георги", Role.PARTNER);

 Job job = jobService.submitJob(
         georgi, "maritsa-small-1", 10_000);

 jobService.startJob(job.getId());

 doThrow(new RuntimeException("Email server unavailable"))
         .when(notificationService)
         .send(georgi, "Job #1 completed");

 assertThatCode(() -> jobService.completeJob(job.getId()))
         .doesNotThrowAnyException();

 assertThat(job.getStatus())
         .isEqualTo(JobStatus.COMPLETED);

 assertThat(job.getModel().isBusy())
         .isFalse();

 assertThat(georgi.getUsedTokensThisMonth())
         .isEqualTo(10_000L);

 verify(billingService, times(1))
         .charge(georgi, job.getPrice());

 verify(notificationService, times(1))
         .send(georgi, "Job #1 completed");
}


  // Тикет #104

@Test
void ticket104PaymentRetry() {
 Client ana = spy(new Client("Ана", Role.STUDENT));

 Job job = jobService.submitJob(
         ana, "maritsa-small-1", 10_000);

 jobService.startJob(job.getId());

 doThrow(PaymentDeclinedException.class)
         .doNothing()
         .when(billingService)
         .charge(ana, job.getPrice());

 // first try - plashtaneto otkazano
 assertThatThrownBy(() -> jobService.completeJob(job.getId()))
         .isExactlyInstanceOf(ModelRentException.class)
         .hasMessage("Payment declined");

 assertThat(job.getStatus())
         .isEqualTo(JobStatus.RUNNING);

 assertThat(job.getModel().isBusy())
         .isTrue();

 assertThat(ana.getUsedTokensThisMonth())
         .isZero();

 verify(ana, never()).addUsedTokens(anyLong());
 verifyNoInteractions(notificationService);

 verify(billingService, times(1))
         .charge(ana, job.getPrice());

 // second try - plashtaneto uspeshno
 assertThatCode(() -> jobService.completeJob(job.getId()))
         .doesNotThrowAnyException();

 assertThat(job.getStatus())
         .isEqualTo(JobStatus.COMPLETED);

 assertThat(job.getModel().isBusy())
         .isFalse();

 assertThat(ana.getUsedTokensThisMonth())
         .isEqualTo(10_000L);

 verify(billingService, times(2))
         .charge(ana, job.getPrice());

 verify(ana, times(1))
         .addUsedTokens(10_000L);

 verify(notificationService, times(1))
         .send(ana, "Job #1 completed");
}

  // Тикет #105

@Test
void ticket105FreeJobUsesTokens() {
 Client maria = new Client("Мария", Role.PHD);

 Job job = jobService.submitJob(
         maria, "maritsa-small-1", 1);

 assertThat(job.getPrice())
         .isEqualByComparingTo("0.00");

 assertThat(maria.getUsedTokensThisMonth())
         .isZero();

 jobService.startJob(job.getId());
 jobService.completeJob(job.getId());

 assertThat(job.getStatus())
         .isEqualTo(JobStatus.COMPLETED);

 assertThat(maria.getUsedTokensThisMonth())
         .isEqualTo(1L);

 verifyNoInteractions(billingService);

 verify(notificationService, times(1))
         .send(maria, "Job #1 completed");
}
}
