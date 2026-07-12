package com.piggymetrics.account.client;

import com.piggymetrics.account.domain.Account;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;

/**
 * @author cdov
 */
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(properties = {
        "feign.hystrix.enabled=true",
        "spring.cloud.openfeign.circuitbreaker.enabled=true"
})
public class StatisticsServiceClientFallbackTest {
    @Autowired
    private StatisticsServiceClient statisticsServiceClient;

    @Autowired
    private StatisticsServiceClientFallback statisticsServiceClientFallback;

    @BeforeEach
    public void setup(CapturedOutput outputCapture) {
        // CapturedOutput is automatically reset by OutputCaptureExtension before each test
    }

    @Test
    public void testUpdateStatisticsWithFailFallback(CapturedOutput outputCapture){
        // Test that the fallback logs the expected error message
        statisticsServiceClientFallback.updateStatistics("test", new Account());

        assertThat(outputCapture.getAll(), containsString("Error during update statistics for account: test"));
    }

}
