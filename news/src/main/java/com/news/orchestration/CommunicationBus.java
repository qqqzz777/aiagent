package com.news.orchestration;

import com.news.agent.BaseAgent;
import com.news.model.AgentMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;

public class CommunicationBus {

    private final BlockingQueue<AgentMessage> messageQueue = new LinkedBlockingQueue<>(1000);
    private final Map<String, List<AgentMessage>> inboxes = new ConcurrentHashMap<>();
    private final List<BaseAgent> registeredAgents = new ArrayList<>();
    private volatile boolean running = true;
    private Thread messageProcessor;

    public CommunicationBus() {
        messageProcessor = new Thread(this::processMessages);
        messageProcessor.setName("comm-bus");
        messageProcessor.setDaemon(true);
        messageProcessor.start();
    }

    public void registerAgent(BaseAgent agent) {
        registeredAgents.add(agent);
        inboxes.putIfAbsent(agent.getName(), new ArrayList<>());
    }

    public void send(AgentMessage message) {
        try {
            messageQueue.put(message);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public void broadcast(AgentMessage message) {
        for (BaseAgent agent : registeredAgents) {
            if (!agent.getName().equals(message.getFromAgent())) {
                AgentMessage broadcastMsg = new AgentMessage(
                        message.getFromAgent(),
                        agent.getName(),
                        message.getType(),
                        message.getSubject(),
                        message.getContent()
                );
                broadcastMsg.setMetadata(message.getMetadata());
                send(broadcastMsg);
            }
        }
    }

    private void processMessages() {
        while (running) {
            try {
                AgentMessage message = messageQueue.take();

                if ("ALL".equals(message.getToAgent())) {
                    for (BaseAgent agent : registeredAgents) {
                        if (!agent.getName().equals(message.getFromAgent())) {
                            deliverMessage(agent.getName(), message);
                        }
                    }
                } else {
                    deliverMessage(message.getToAgent(), message);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private void deliverMessage(String agentName, AgentMessage message) {
        List<AgentMessage> inbox = inboxes.get(agentName);
        if (inbox != null) {
            synchronized (inbox) {
                inbox.add(message);
                inbox.notifyAll();
            }
        }
    }

    public List<AgentMessage> getInbox(String agentName) {
        List<AgentMessage> inbox = inboxes.get(agentName);
        if (inbox == null) return List.of();
        synchronized (inbox) {
            List<AgentMessage> messages = new ArrayList<>(inbox);
            return messages;
        }
    }

    public List<AgentMessage> getUnreadMessages(String agentName) {
        return getInbox(agentName).stream()
                .filter(m -> !m.isRead())
                .toList();
    }

    public void markAsRead(String agentName, String messageId) {
        List<AgentMessage> inbox = inboxes.get(agentName);
        if (inbox != null) {
            synchronized (inbox) {
                inbox.stream()
                        .filter(m -> m.getId().equals(messageId))
                        .findFirst()
                        .ifPresent(m -> m.setRead(true));
            }
        }
    }

    public int getQueueSize() {
        return messageQueue.size();
    }

    public Map<String, Integer> getInboxSizes() {
        Map<String, Integer> sizes = new ConcurrentHashMap<>();
        for (Map.Entry<String, List<AgentMessage>> entry : inboxes.entrySet()) {
            synchronized (entry.getValue()) {
                sizes.put(entry.getKey(), entry.getValue().size());
            }
        }
        return sizes;
    }

    public void shutdown() {
        running = false;
        messageProcessor.interrupt();
    }
}
