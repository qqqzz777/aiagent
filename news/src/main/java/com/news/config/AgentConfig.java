package com.news.config;

import com.news.agent.AgentRegistry;
import com.news.orchestration.CommunicationBus;
import com.news.orchestration.Orchestrator;
import com.news.orchestration.WorkflowEngine;
import com.news.service.LLMService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AgentConfig {

    @Bean
    public CommunicationBus communicationBus() {
        return new CommunicationBus();
    }

    @Bean
    public AgentRegistry agentRegistry(CommunicationBus communicationBus, LLMService llmService) {
        return new AgentRegistry(communicationBus, llmService);
    }

    @Bean
    public Orchestrator orchestrator(AgentRegistry agentRegistry, CommunicationBus communicationBus) {
        return new Orchestrator(agentRegistry, communicationBus);
    }

    @Bean
    public WorkflowEngine workflowEngine(AgentRegistry agentRegistry, CommunicationBus communicationBus) {
        return new WorkflowEngine(agentRegistry, communicationBus);
    }
}
