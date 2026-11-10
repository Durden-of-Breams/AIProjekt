package org.example.aiprojekttest.service;

import jakarta.transaction.Transactional;
import org.example.aiprojekttest.DTOs.RoastDTO;
import org.example.aiprojekttest.DTOs.RoastRequest;
import org.example.aiprojekttest.DTOs.RoastResponse;
import org.example.aiprojekttest.model.Idea;
import org.example.aiprojekttest.model.Roast;
import org.example.aiprojekttest.repository.IdeaRepository;
import org.example.aiprojekttest.repository.RoastRepository;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RoastService {

    private static final String INSTRUCTIONS = """
            Roast the user's idea brutally and explain why it is flawed, impractical, or stupid.
            Be direct, witty, and unapologetically critical. Do not sugarcoat the feedback or become encouraging.
            Rate the idea's stupidity on a scale from 1.0 to 10.0, where 1.0 means perfectly reasonable and 10.0 means unbelievably stupid.
            Keep the response concise and under 100 words.
            """;

    private static final String GORDON_PERSONALITY = """
            Roast it as a furious, high-standards celebrity chef would.
            Use sharp kitchen metaphors, theatrical frustration, and a few familiar chef-style put-downs.
            """;

    private static final String FURRY_PERSONALITY = """
            Roast it as a playful furry character. Use **nuzzles you** and roleplay type sayings.
            Use clean animal-themed expressions, occasional roleplay-style actions, and over-the-top howling energy.
            """;

    private static final String NERD_PERSONALITY = """
            Roast it as an obsessive technical nerd.
            Point out broken assumptions, edge cases, scaling problems, and bad architecture with precise, entertaining jargon.
            """;


    private final RoastRepository roastRepository;
    private final IdeaRepository ideaRepository;
    private final ChatClient chatClient;

    public RoastService(RoastRepository roastRepository, IdeaRepository ideaRepository, ChatClient.Builder builder) {
        this.roastRepository = roastRepository;
        this.ideaRepository = ideaRepository;
        this.chatClient = builder.build();
    }

    public RoastResponse demo(RoastRequest roastRequest) {

        return chatClient.prompt().system(INSTRUCTIONS + "\n" + personalityInstructions(roastRequest.personality()))
                .user(roastRequest.roastBody())
                .call()
                .entity(RoastResponse.class, spec -> spec.useProviderStructuredOutput());
    }

    private String personalityInstructions(String personality) {
        if (personality == null) {
            return GORDON_PERSONALITY;
        }

        return switch (personality) {
            case "furry" -> FURRY_PERSONALITY;
            case "nerd" -> NERD_PERSONALITY;
            case "gordon" -> GORDON_PERSONALITY;
            default -> GORDON_PERSONALITY;
        };
    }


    @Transactional
    public void addRoastToIdea(Roast roast, long ideaId) {
        Idea idea = ideaRepository.findById(ideaId)
                .orElseThrow(() -> new IllegalArgumentException("Idea not found: " + ideaId));

        idea.addRoast(roast);
        ideaRepository.save(idea);
    }


    public Roast saveRoast(Roast roast) {
        return roastRepository.save(roast);
    }

    @Transactional
    public void deleteRoast(long roastId) {
        Roast roast = roastRepository.findById(roastId)
                .orElseThrow(() -> new IllegalArgumentException("Roast not found: " + roastId));

        Idea idea = roast.getIdea();

        if (idea != null) {
            idea.removeRoast(roast);
        }
    }

    @Transactional
    public Roast createRoast(Roast roast, long ideaId) {
        Idea idea = ideaRepository.findById(ideaId)
                .orElseThrow(() -> new IllegalArgumentException("Idea not found: " + ideaId));

        idea.addRoast(roast);
        ideaRepository.save(idea);
        return roast;
    }

    public List<Roast> findAllRoasts() {
        return roastRepository.findAll();
    }


    @Transactional
    public RoastDTO generateAndSaveRoast(RoastRequest request) {

        RoastResponse response = demo(request);

        Idea idea = new Idea();
        idea.setIdea(request.roastBody());

        Roast roast = new Roast(response.roastBody(), response.roastScore(), null);

        idea.addRoast(roast);

        Idea savedIdea = ideaRepository.save(idea);

        return new RoastDTO(roast.getId(), savedIdea.getIdea(), roast.getRoast(), roast.getRoastScore());
    }
}
