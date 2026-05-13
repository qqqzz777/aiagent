package com.news.agent;

import com.news.model.AgentMessage;
import com.news.model.AgentRole;
import com.news.orchestration.CommunicationBus;
import com.news.service.LLMService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AgentRegistry {

    private final Map<String, BaseAgent> agents = new ConcurrentHashMap<>();
    private final CommunicationBus communicationBus;
    private final LLMService llmService;

    public AgentRegistry(CommunicationBus communicationBus, LLMService llmService) {
        this.communicationBus = communicationBus;
        this.llmService = llmService;
        initDefaultAgents();
    }

    private void initDefaultAgents() {
        register(new CoordinatorAgent("Coordinator-01", AgentRole.COORDINATOR, communicationBus, llmService));
        register(new CollectorAgent("Collector-01", AgentRole.COLLECTOR, communicationBus, llmService));
        register(new CollectorAgent("Collector-02", AgentRole.COLLECTOR, communicationBus, llmService));
        register(new EditorAgent("Editor-01", AgentRole.EDITOR, communicationBus, llmService));
        register(new EditorAgent("Editor-02", AgentRole.EDITOR, communicationBus, llmService));
        register(new AnalystAgent("Analyst-01", AgentRole.ANALYST, communicationBus, llmService));
        register(new PublisherAgent("Publisher-01", AgentRole.PUBLISHER, communicationBus, llmService));
    }

    public void register(BaseAgent agent) {
        agents.put(agent.getName(), agent);
    }

    public void unregister(String agentName) {
        agents.remove(agentName);
    }

    public BaseAgent getAgent(String name) {
        return agents.get(name);
    }

    public List<BaseAgent> getAgentsByRole(AgentRole role) {
        List<BaseAgent> result = new ArrayList<>();
        for (BaseAgent agent : agents.values()) {
            if (agent.getRole() == role) {
                result.add(agent);
            }
        }
        return result;
    }

    public BaseAgent getAvailableAgent(AgentRole role) {
        return getAgentsByRole(role).stream()
                .filter(BaseAgent::isActive)
                .findFirst()
                .orElse(null);
    }

    public List<BaseAgent> getAllAgents() {
        return new ArrayList<>(agents.values());
    }

    public int getAgentCount() {
        return agents.size();
    }

    public void sendMessageToRole(AgentRole role, AgentMessage message) {
        for (BaseAgent agent : getAgentsByRole(role)) {
            AgentMessage personalMessage = new AgentMessage(
                    message.getFromAgent(),
                    agent.getName(),
                    message.getType(),
                    message.getSubject(),
                    message.getContent()
            );
            communicationBus.send(personalMessage);
        }
    }
}
