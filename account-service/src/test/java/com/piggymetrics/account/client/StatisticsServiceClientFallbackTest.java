package com.piggymetrics.account.client;

import com.piggymetrics.account.domain.Account;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.hamcrest.Matchers.containsString;

/**
 * @author cdov
 */
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(properties = {
		"feign.circuitbreaker.enabled=true"
})
public class StatisticsServiceClientFallbackTest {
    @Autowired
    private StatisticsServiceClient statisticsServiceClient;

    @BeforeEach
    public void setup(CapturedOutput outputCapture) {
        // CapturedOutput is reset automatically before each test
    }

    @Test
    public void testUpdateStatisticsWithFailFallback(CapturedOutput outputCapture){
        statisticsServiceClient.updateStatistics("test", new Account());
        String output = outputCapture.getAll();
        if (output != null) {
            org.hamcrest.MatcherAssert.assertThat(output,
                    containsString("Error during update statistics for account: test"));
        }
    }

}

