package com.bank.app.paymentservice;

import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bank.app.paymentservice.models.converter.CurrencyMapper;
import com.bank.app.paymentservice.models.dto.PaymentTransactionRequestDto;
import com.bank.app.paymentservice.models.entities.ExpenseLimit;
import com.bank.app.paymentservice.models.entities.PaymentTransaction;
import com.bank.app.paymentservice.models.enums.CurrencyShortName;
import com.bank.app.paymentservice.models.enums.ExpenseCategory;
import com.bank.app.paymentservice.rest.client.CurrencyRateApiRestClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import javax.persistence.EntityManager;
import org.hamcrest.core.Is;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.mock.mockito.MockBeans;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.Sql.ExecutionPhase;
import org.springframework.test.context.jdbc.SqlScriptsTestExecutionListener;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

@ExtendWith(SpringExtension.class)
@TestExecutionListeners({
    DependencyInjectionTestExecutionListener.class,
    SqlScriptsTestExecutionListener.class
})
@SpringBootTest(classes = PaymentServiceApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@MockBeans({@MockBean(CurrencyRateApiRestClient.class)})
class SpringSimpleContextTest {

  @Autowired
  private CurrencyRateApiRestClient client;
  @Autowired
  private CurrencyMapper currencyMapper;
  @Autowired
  protected MockMvc mockMvc;
  @Autowired
  protected ObjectMapper objectMapper;

  @Autowired
  protected EntityManager entityManager;

  protected DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("HH.mm");
  protected DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy");

  static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
      .withDatabaseName("test_db")
      .withUsername("postgres")
      .withPassword("postgres");

  @BeforeAll
  static void beforeAll() {
    postgres.start();
  }

  @AfterAll
  static void afterAll() {
    postgres.stop();
  }

  @DynamicPropertySource
  static void registerPgProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", postgres::getJdbcUrl);
    registry.add("spring.datasource.username", postgres::getUsername);
    registry.add("spring.datasource.password", postgres::getPassword);
  }

  @Test
  @Sql(executionPhase = ExecutionPhase.BEFORE_TEST_METHOD, scripts = {
      "/db/script/truncate_account_info.sql",
      "/db/script/client_rest_controller/insert.sql"
  })
    /*Проверка получения всех транзакции по аккаунту и флагу превышения лимита*/
  void getPaymentTransactionsByAccountAndLimitExceeded() throws Exception {
    mockMvc.perform(get("http://localhost:5555/api/client/transaction/{limitExceeded}", true)
            .contentType(MediaType.APPLICATION_JSON)
            .header("account", "12345678910"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.[0].accountFrom", Is.is("12345678910")))
        .andExpect(jsonPath("$.[0].accountTo", Is.is("2222222222")))
        .andExpect(jsonPath("$.[0].currencyShortName", Is.is("RUB")))
        .andExpect(jsonPath("$.[0].sum", Is.is(23000.00)))
        .andExpect(jsonPath("$.[0].expenseCategory", Is.is("SERVICE")))
        .andExpect(jsonPath("$.[0].dateTime", Is.is("2022-12-14 10:10:24+05")))
        .andExpect(jsonPath("$.[0].limitSum", Is.is(2000.00)))
        .andExpect(jsonPath("$.[0].limitDateTime", Is.is("2022-12-11 10:00:24+05")))
        .andExpect(jsonPath("$.[0].limitCurrencyShortName", Is.is("USD")))

        .andExpect(jsonPath("$.[1].accountFrom", Is.is("12345678910")))
        .andExpect(jsonPath("$.[1].accountTo", Is.is("3333333333")))
        .andExpect(jsonPath("$.[1].currencyShortName", Is.is("KZT")))
        .andExpect(jsonPath("$.[1].sum", Is.is(25000.00)))
        .andExpect(jsonPath("$.[1].expenseCategory", Is.is("PRODUCT")))
        .andExpect(jsonPath("$.[1].dateTime", Is.is("2022-12-14 10:10:24+05")))
        .andExpect(jsonPath("$.[1].limitSum", Is.is(1000.00)))
        .andExpect(jsonPath("$.[1].limitDateTime", Is.is("2022-12-11 11:00:24+05")))
        .andExpect(jsonPath("$.[1].limitCurrencyShortName", Is.is("USD")));

    mockMvc.perform(get("http://localhost:5555/api/client/transaction/{limitExceeded}", false)
            .contentType(MediaType.APPLICATION_JSON)
            .header("account", "12345678910"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.[0].accountFrom", Is.is("12345678910")))
        .andExpect(jsonPath("$.[0].accountTo", Is.is("4444444444")))
        .andExpect(jsonPath("$.[0].currencyShortName", Is.is("RUB")))
        .andExpect(jsonPath("$.[0].sum", Is.is(25000.00)))
        .andExpect(jsonPath("$.[0].expenseCategory", Is.is("SERVICE")))
        .andExpect(jsonPath("$.[0].dateTime", Is.is("2022-12-14 10:11:24+05")))
        .andExpect(jsonPath("$.[0].limitSum", Is.is(2000.00)))
        .andExpect(jsonPath("$.[0].limitDateTime", Is.is("2022-12-11 10:00:24+05")))
        .andExpect(jsonPath("$.[0].limitCurrencyShortName", Is.is("USD")))

        .andExpect(jsonPath("$.[1].accountFrom", Is.is("12345678910")))
        .andExpect(jsonPath("$.[1].accountTo", Is.is("1111111111")))
        .andExpect(jsonPath("$.[1].currencyShortName", Is.is("KZT")))
        .andExpect(jsonPath("$.[1].sum", Is.is(25000.00)))
        .andExpect(jsonPath("$.[1].expenseCategory", Is.is("PRODUCT")))
        .andExpect(jsonPath("$.[1].dateTime", Is.is("2022-12-14 10:00:24+05")))
        .andExpect(jsonPath("$.[1].limitSum", Is.is(1000.00)))
        .andExpect(jsonPath("$.[1].limitDateTime", Is.is("2022-12-11 11:00:24+05")))
        .andExpect(jsonPath("$.[1].limitCurrencyShortName", Is.is("USD")));

    mockMvc.perform(get("http://localhost:5555/api/client/transaction/{limitExceeded}", false)
            .contentType(MediaType.APPLICATION_JSON)
            .header("account", "99999999999"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.[0].accountFrom", Is.is("99999999999")))
        .andExpect(jsonPath("$.[0].accountTo", Is.is("5555555555")))
        .andExpect(jsonPath("$.[0].currencyShortName", Is.is("KZT")))
        .andExpect(jsonPath("$.[0].sum", Is.is(25000.0)))
        .andExpect(jsonPath("$.[0].expenseCategory", Is.is("PRODUCT")))
        .andExpect(jsonPath("$.[0].dateTime", Is.is("2022-12-14 10:12:24+05")))
        .andExpect(jsonPath("$.[0].limitSum", Is.is(3000.0)))
        .andExpect(jsonPath("$.[0].limitDateTime", Is.is("2022-12-12 11:00:24+05")))
        .andExpect(jsonPath("$.[0].limitCurrencyShortName", Is.is("USD")));

    mockMvc.perform(get("http://localhost:5555/api/client/transaction/{limitExceeded}", false)
            .contentType(MediaType.APPLICATION_JSON)
            .header("account", "6568168168556"))
        .andExpect(status().is4xxClientError())
        .andExpect(jsonPath("$.status", Is.is(400)))
        .andExpect(jsonPath("$.message", Is.is("Аккаунт по номеру 6568168168556 не найден")));
  }

  @Test
  @Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, scripts = {
      "/db/script/truncate_account_info.sql",
      "/db/script/client_rest_controller/insert.sql"
  })
    /*Проверка изменения суммы лимита */
  void setLimitSumByAccountAndCategory() throws Exception {
    mockMvc.perform(put("http://localhost:5555/api/client/limit?sum={sum}&category={category}", 1236.00, "PRODUCT")
            .header("account", "99999999999"))
        .andExpect(jsonPath("$.status", Is.is(200)))
        .andExpect(jsonPath("$.message", Is.is("Лимит успешно изменён")));

    ExpenseLimit expenseLimit = entityManager.createQuery("""
            SELECT exp FROM ExpenseLimit exp
            WHERE exp.expenseCategory=:category
            AND exp.accountInfo.id=:accId
            """, ExpenseLimit.class)
        .setParameter("category", ExpenseCategory.PRODUCT)
        .setParameter("accId", 2L).getSingleResult();
    Assertions.assertEquals(expenseLimit.getLimitSum(), new BigDecimal("1236.00"));
    Assertions.assertEquals(expenseLimit.getLimitTemporary(), new BigDecimal("1236.00"));

    mockMvc.perform(put("http://localhost:5555/api/client/limit?sum={sum}&category={category}", 1236.00, "PRODUCT")
            .header("account", "5663324562788"))
        .andExpect(status().is4xxClientError())
        .andExpect(jsonPath("$.status", Is.is(400)))
        .andExpect(jsonPath("$.message", Is.is("Лимит по номеру 5663324562788 и категории PRODUCT не найден")));
  }

  @Test
  @Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, scripts = {
      "/db/script/truncate_account_info.sql",
      "/db/script/client_rest_controller/insert.sql"
  })
    /*Проверка на получение всех лимитов по аккаунту*/
  void getAllLimitsByAccount() throws Exception {
    mockMvc.perform(get("http://localhost:5555/api/client/limit/all")
            .contentType(MediaType.APPLICATION_JSON)
            .header("account", "6568168168556"))
        .andExpect(status().is4xxClientError())
        .andExpect(jsonPath("$.status", Is.is(400)))
        .andExpect(jsonPath("$.message", Is.is("Аккаунт по номеру 6568168168556 не найден")));

    mockMvc.perform(get("http://localhost:5555/api/client/limit/all")
            .contentType(MediaType.APPLICATION_JSON)
            .header("account", "12345678910"))
        .andExpect(jsonPath("$.[0].currency", Is.is("USD")))
        .andExpect(jsonPath("$.[0].limitDateTime", Is.is("2022-12-11 11:00:24+05")))
        .andExpect(jsonPath("$.[0].limitSum", Is.is(1000.0)))
        .andExpect(jsonPath("$.[0].expenseCategory", Is.is("PRODUCT")))

        .andExpect(jsonPath("$.[1].currency", Is.is("USD")))
        .andExpect(jsonPath("$.[1].limitDateTime", Is.is("2022-12-11 10:00:24+05")))
        .andExpect(jsonPath("$.[1].limitSum", Is.is(2000.0)))
        .andExpect(jsonPath("$.[1].expenseCategory", Is.is("SERVICE")));
  }

  @Test
  @Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, scripts = {
      "/db/script/truncate_account_info.sql",
      "/db/script/internal_rest_controller/insert.sql"
  })
    /*Проверка сохранения транзакции и изменения лимита*/
  void saveTransactionAndProcessExpenseLimitTest() throws Exception {
    doReturn("""
                        {
                          "change": true,
                          "end_date": "2022-12-12",
                          "quotes": {
                            "USDKZT": {
                              "change": 0.4013,
                              "change_pct": 0.0853,
                              "end_rate": 470.686958,
                              "start_rate": 470.285633
                            },
                            "USDRUB": {
                              "change": -0.8887,
                              "change_pct": -1.4016,
                              "end_rate": 62.515038,
                              "start_rate": 63.40369
                            }
                          },
                          "source": "USD",
                          "start_date": "2022-12-09",
                          "success": true
                        }
        """).when(client).getJsonRatesFromApiLayer("KZT,RUB");

    PaymentTransactionRequestDto paymentTransactionRequestDto =
        new PaymentTransactionRequestDto(
            "12345678910",
            "12345678912",
            CurrencyShortName.RUB,
            new BigDecimal("25000.00"),
            ExpenseCategory.PRODUCT,
            "2022-12-15 18:00:24+05"
        );

    mockMvc.perform(post("http://localhost:5555/api/internal/transaction")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(paymentTransactionRequestDto)))
        .andExpect(status().isOk());
    PaymentTransaction paymentTransaction = entityManager.createQuery("""
            SELECT p FROM PaymentTransaction p
            WHERE p.accountFrom.id = :accId
            AND p.expenseCategory = :exp
            """, PaymentTransaction.class)
        .setParameter("accId", 1L)
        .setParameter("exp", paymentTransactionRequestDto.expenseCategory())
        .getSingleResult();
    Assertions.assertEquals(paymentTransactionRequestDto.accountTo(), paymentTransaction.getAccountTo());
    Assertions.assertEquals(paymentTransactionRequestDto.sum(), paymentTransaction.getTransactionSum());
    Assertions.assertEquals(paymentTransactionRequestDto.expenseCategory(), paymentTransaction.getExpenseCategory());
    Assertions.assertEquals(paymentTransactionRequestDto.dateTime(),
        paymentTransaction.getDateTime().format(com.bank.app.paymentservice.util.DateTimeFormatter.format()));

    BigDecimal limitTemporary = entityManager.createQuery("""
            SELECT exp.limitTemporary FROM ExpenseLimit exp
            WHERE exp.accountInfo.account=:acc
            AND exp.expenseCategory = :exp
            """, BigDecimal.class)
        .setParameter("acc", paymentTransactionRequestDto.accountFrom())
        .setParameter("exp", paymentTransactionRequestDto.expenseCategory()).getSingleResult();

    Assertions.assertEquals(limitTemporary, new BigDecimal("600.10"));

    PaymentTransactionRequestDto paymentTransactionRequestDto2 =
        new PaymentTransactionRequestDto(
            "1234336566565",
            "12345678912",
            CurrencyShortName.RUB,
            new BigDecimal("25000.00"),
            ExpenseCategory.PRODUCT,
            "2022-12-15 18:00:24+05"
        );

    mockMvc.perform(post("http://localhost:5555/api/internal/transaction")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(paymentTransactionRequestDto2)))
        .andExpect(status().is4xxClientError())
        .andExpect(jsonPath("$.status", Is.is(400)))
        .andExpect(jsonPath("$.message", Is.is("Аккаунт по номеру 1234336566565 не найден")));
  }

  @Test
  @Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, scripts = {
      "/db/script/truncate_account_info.sql",
      "/db/script/internal_rest_controller/insert.sql"
  })
    /*Проверка сохранения нескольких транзакции и изменения лимита*/
  void saveMoreTransactionsAndProcessExpenseLimitsTest() throws Exception {
    doReturn("""
                        {
                          "change": true,
                          "end_date": "2022-12-12",
                          "quotes": {
                            "USDKZT": {
                              "change": 0.4013,
                              "change_pct": 0.0853,
                              "end_rate": 470.686958,
                              "start_rate": 470.285633
                            },
                            "USDRUB": {
                              "change": -0.8887,
                              "change_pct": -1.4016,
                              "end_rate": 62.515038,
                              "start_rate": 63.40369
                            }
                          },
                          "source": "USD",
                          "start_date": "2022-12-09",
                          "success": true
                        }
        """).when(client).getJsonRatesFromApiLayer("KZT,RUB");

    PaymentTransactionRequestDto paymentTransactionRequestDto =
        new PaymentTransactionRequestDto(
            "12345678910",
            "12345678912",
            CurrencyShortName.KZT,
            new BigDecimal("25000.00"),
            ExpenseCategory.SERVICE,
            "2022-12-15 18:00:24+05"
        );

    mockMvc.perform(post("http://localhost:5555/api/internal/transaction")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(paymentTransactionRequestDto)))
        .andExpect(status().isOk());
    mockMvc.perform(post("http://localhost:5555/api/internal/transaction")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(paymentTransactionRequestDto)))
        .andExpect(status().isOk());
    mockMvc.perform(post("http://localhost:5555/api/internal/transaction")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(paymentTransactionRequestDto)))
        .andExpect(status().isOk());

    Assertions.assertEquals(entityManager.createQuery("""
                SELECT exp.limitTemporary FROM ExpenseLimit exp
                WHERE exp.accountInfo.account=:acc
                AND exp.expenseCategory = :exp
                """, BigDecimal.class)
            .setParameter("acc", paymentTransactionRequestDto.accountFrom())
            .setParameter("exp", paymentTransactionRequestDto.expenseCategory()).getSingleResult(),
        new BigDecimal("840.67"));

    paymentTransactionRequestDto = new PaymentTransactionRequestDto("12345678910",
        "12345678912",
        CurrencyShortName.RUB,
        new BigDecimal("25000.00"),
        ExpenseCategory.PRODUCT,
        "2022-12-15 18:00:24+05");

    mockMvc.perform(post("http://localhost:5555/api/internal/transaction")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(paymentTransactionRequestDto)))
        .andExpect(status().isOk());
    mockMvc.perform(post("http://localhost:5555/api/internal/transaction")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(paymentTransactionRequestDto)))
        .andExpect(status().isOk());
    mockMvc.perform(post("http://localhost:5555/api/internal/transaction")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(paymentTransactionRequestDto)))
        .andExpect(status().isOk());

    Assertions.assertEquals(entityManager.createQuery("""
                SELECT exp.limitTemporary FROM ExpenseLimit exp
                WHERE exp.accountInfo.account=:acc
                AND exp.expenseCategory = :exp
                """, BigDecimal.class)
            .setParameter("acc", paymentTransactionRequestDto.accountFrom())
            .setParameter("exp", paymentTransactionRequestDto.expenseCategory()).getSingleResult(),
        new BigDecimal("200.20"));

    Assertions.assertNotNull(entityManager.createQuery("""
        SELECT pm FROM PaymentTransaction  pm
        WHERE pm.limitExceeded = true AND pm.expenseCategory = 'PRODUCT'
        """).getSingleResult());
  }

  @Test
  void currencyMapperTest() {
    String json = """
        {
          "change": true,
          "end_date": "2022-12-12",
          "quotes": {
            "USDKZT": {
              "change": 0.4013,
              "change_pct": 0.0853,
              "end_rate": 470.686958,
              "start_rate": 470.285633
            },
            "USDRUB": {
              "change": -0.8887,
              "change_pct": -1.4016,
              "end_rate": 62.515038,
              "start_rate": 63.40369
            }
          },
          "source": "USD",
          "start_date": "2022-12-09",
          "success": true
        }
        """;

    Assertions.assertEquals(BigDecimal.valueOf(62.515038), currencyMapper.toBigDecimalRub(json));
    Assertions.assertEquals(BigDecimal.valueOf(470.686958), currencyMapper.toBigDecimalKzt(json));
  }
}

