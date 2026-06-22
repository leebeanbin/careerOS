package com.careeros.global.ai.harness;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
@ConfigurationProperties(prefix = "app.harness")
public class HarnessProperties {

    private Map<String, String> models = new HashMap<>();
    private String planner = "default";
    private String evaluator = "default";
    private String retry = "fallback";
    private Map<String, Integer> budget = new HashMap<>();

    public Map<String, String> getModels() { return models; }
    public void setModels(Map<String, String> models) { this.models = models; }

    public String getPlanner() { return planner; }
    public void setPlanner(String planner) { this.planner = planner; }

    public String getEvaluator() { return evaluator; }
    public void setEvaluator(String evaluator) { this.evaluator = evaluator; }

    public String getRetry() { return retry; }
    public void setRetry(String retry) { this.retry = retry; }

    public Map<String, Integer> getBudget() { return budget; }
    public void setBudget(Map<String, Integer> budget) { this.budget = budget; }

    public String modelFor(String stepName) {
        return models.getOrDefault(stepName, "gpt-4o-mini");
    }

    public int budgetFor(String stepName) {
        return budget.getOrDefault(stepName, 8000);
    }
}
