package com.aiplatform.application.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

import com.aiplatform.governmentvalidation.pipeline.BatchRunReport;
import com.aiplatform.governmentvalidation.pipeline.ErrorResolutionPipeline;

/**
 * Demo only: runs the error resolution pipeline on the seeded batch at startup and prints each step.
 * Turn it off with {@code aiplatform.demo.enabled=false}.
 */
@Component
@ConditionalOnBooleanProperty("aiplatform.demo.enabled")
public class GovValidationDemoRunner implements CommandLineRunner {

    private final ErrorResolutionPipeline pipeline;
    private final String batchId;
    private final String showPayloadFor;

    public GovValidationDemoRunner(ErrorResolutionPipeline pipeline,
                                   @Value("${aiplatform.demo.batch-id}") String batchId,
                                   @Value("${aiplatform.demo.show-payload-for:}") String showPayloadFor) {
        this.pipeline = pipeline;
        this.batchId = batchId;
        this.showPayloadFor = showPayloadFor.isBlank() ? null : showPayloadFor;
    }

    @Override
    public void run(String... args) {
        System.out.println(BatchRunReport.format(pipeline.run(batchId), showPayloadFor));
    }
}
