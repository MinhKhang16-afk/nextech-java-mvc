# NEXTECH – AI Integration Architecture

## Architecture

The AI sales-report flow follows this sequence:

1. **Frontend (Thymeleaf)** – the admin selects a reporting period, reference date, and optional product category.
2. **AdminController** – validates the request and delegates the work; it does not contain SQL or prompt-construction logic.
3. **StatisticsService** – coordinates the reporting period and obtains aggregate values through AdminAnalyticsRepository.
4. **MySQL** – remains the source of truth for sales, orders, products, and inventory data.
5. **RevenueAiSnapshot** – carries only aggregated, non-personal information and product summaries to the AI layer.
6. **AIAnalyticsService** – creates the analysis prompt and calls Spring AI ChatClient.
7. **Spring AI Google GenAI starter** – adapts the portable ChatClient API to Google's Gemini model.
8. **admin/ai-report.html** – displays the resulting report.

## Main classes

- AdminController: HTTP validation, authorization boundary, and page navigation.
- StatisticsService: dashboard aggregates and the comparable current/previous-period AI snapshot.
- AdminAnalyticsRepository: parameterized SQL queries using JdbcTemplate.
- RevenueAiSnapshot: AI input DTO.
- AIAnalyticsService: prompt policy, model invocation, safe error translation.
- ChatClient: Spring AI abstraction used to communicate with Gemini.

## Configuration

Set these values only in the private Codespaces .env file:

GEMINI_API_KEY=your-private-google-ai-studio-key
GEMINI_MODEL=gemini-3.1-flash-lite

Docker Compose enables the Spring AI Google GenAI chat provider only when GEMINI_API_KEY is non-empty. The application can therefore start with AI disabled when no key is configured. The key must never be committed to Git.

## Data and safety boundaries

- The browser sends filters only. It does not submit revenue or order totals as trusted data.
- SQL is executed by the backend. MySQL remains the source of truth.
- The AI receives aggregate revenue/order/inventory values and product summaries only; customer personal data is not included.
- AI-generated explanations are hypotheses, not verified business causes.
- Generating a report is an explicit admin action. Opening the dashboard does not call Gemini.
- No model training or fine-tuning is performed by this application; it calls the configured hosted Gemini model.

## Dependency compatibility

This project uses Spring Boot 3.5.x with Spring AI 1.1.x, the compatibility line documented by the Spring AI project. The current project pins Spring Boot 3.5.16 and Spring AI 1.1.8.
