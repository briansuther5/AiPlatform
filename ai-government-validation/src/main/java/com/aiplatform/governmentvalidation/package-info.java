/**
 * Government Validation Investigation Agent: investigates nightly government policy validation errors.
 *
 * <p>All domain knowledge (policies, actuarial data, validation rules) lives here, never in ai-core.
 *
 * <p>The nightly flow, in order:
 * <ol>
 *   <li>{@link com.aiplatform.governmentvalidation.grouping} groups a batch's errors by configurable columns.</li>
 *   <li>{@link com.aiplatform.governmentvalidation.enrichment} runs named SQL checks per policy.</li>
 *   <li>{@link com.aiplatform.governmentvalidation.pattern} matches each group against known patterns and finds outliers.</li>
 *   <li>{@link com.aiplatform.governmentvalidation.job} turns every group into a job for Claude.</li>
 *   <li>{@link com.aiplatform.governmentvalidation.pipeline} ties the steps together.</li>
 * </ol>
 */
package com.aiplatform.governmentvalidation;
