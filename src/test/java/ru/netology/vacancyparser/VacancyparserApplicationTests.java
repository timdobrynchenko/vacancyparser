package ru.netology.vacancyparser;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// В тесте не ходим на hh.ru и не отправляем трейсы в Jaeger
@SpringBootTest(properties = {"collector.schedule.enabled=false", "otel.sdk.disabled=true"})
class VacancyparserApplicationTests {

	@Test
	void contextLoads() {
	}

}
