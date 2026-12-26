package ru.netology.vacancyparser.client;

import org.springframework.stereotype.Component;
import ru.netology.vacancyparser.model.Vacancy;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.ZoneOffset;
import java.util.regex.Pattern;

// Собирает из вакансии-примера HTML-страницу с такой же разметкой, как у hh.ru.
@Component
public class SamplePages {

    private static final Pattern DIGIT_SPACE = Pattern.compile("(\\d) (\\d)");
    private static final String[] MENU = {"Вакансии", "Резюме", "Компании", "Зарплаты", "Карьера", "Помощь",
            "Работодателям", "Курсы", "Статьи", "Мобильное приложение"};
    private static final String[] DUTIES = {"разработка и поддержка серверной части сервиса",
            "проектирование REST API и интеграций с внешними системами", "участие в код-ревью и планировании",
            "оптимизация запросов к базе данных", "написание модульных и интеграционных тестов",
            "разбор инцидентов и улучшение мониторинга"};
    private static final String[] CONDITIONS = {"официальное оформление с первого дня", "гибкий график и удаленка",
            "ДМС со стоматологией после испытательного срока", "оплата обучения и конференций",
            "современный стек и сильная команда"};

    private final JsonMapper jsonMapper;

    public SamplePages(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public String render(Vacancy vacancy) {
        StringBuilder html = new StringBuilder(48_000);
        html.append("<!DOCTYPE html><html lang=\"ru\"><head><meta charset=\"utf-8\">")
                .append("<title>Вакансия ").append(escape(vacancy.getTitle())).append(" в ")
                .append(escape(vacancy.getCity())).append("</title>")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
                .append("<script type=\"application/ld+json\">").append(jobPosting(vacancy)).append("</script>")
                .append("<script type=\"application/ld+json\">{\"@context\":\"http://schema.org\",")
                .append("\"@type\":\"BreadcrumbList\",\"itemListElement\":[]}</script>")
                .append("</head><body class=\"s-friendly\">");

        appendHeader(html);

        html.append("<div class=\"main-content\"><div class=\"vacancy-title\"><h1 data-qa=\"vacancy-title\">")
                .append(escape(vacancy.getTitle())).append("</h1></div>");
        if (vacancy.getSalaryText() != null) {
            html.append("<div data-qa=\"vacancy-salary\"><span class=\"magritte-text\">")
                    .append(escape(hhSpaces(vacancy.getSalaryText()))).append("</span></div>");
        }
        html.append("<div class=\"vacancy-company\"><a data-qa=\"vacancy-company-name\" href=\"/employer/1\">")
                .append(escape(vacancy.getCompany())).append("</a></div>")
                .append("<p data-qa=\"vacancy-view-location\">").append(escape(vacancy.getCity())).append("</p>")
                .append("<div data-qa=\"vacancy-description\">").append(description(vacancy)).append("</div>");

        html.append("<div class=\"vacancy-skills\"><h2>Ключевые навыки</h2><ul>");
        if (vacancy.getSkills() != null) {
            for (String skill : vacancy.getSkills().split(",")) {
                html.append("<li data-qa=\"skills-element\"><div class=\"bloko-tag\">")
                        .append(escape(skill.trim())).append("</div></li>");
            }
        }
        html.append("</ul></div></div>");

        appendRelated(html, vacancy);
        appendFooter(html);
        appendState(html, vacancy);
        html.append("</body></html>");
        return html.toString();
    }

    private String jobPosting(Vacancy vacancy) {
        ObjectNode posting = jsonMapper.createObjectNode();
        posting.put("@context", "http://schema.org/");
        posting.put("@type", "JobPosting");
        posting.put("title", vacancy.getTitle());
        posting.put("description", description(vacancy));
        if (vacancy.getPublishedAt() != null) {
            posting.put("datePosted", vacancy.getPublishedAt().atOffset(ZoneOffset.ofHours(3)).toString());
        }
        posting.put("employmentType", "FULL_TIME");
        ObjectNode organization = posting.putObject("hiringOrganization");
        organization.put("@type", "Organization");
        organization.put("name", vacancy.getCompany());
        ObjectNode address = posting.putObject("jobLocation").putObject("address");
        address.put("@type", "PostalAddress");
        address.put("addressLocality", vacancy.getCity());
        address.put("addressCountry", "RU");
        // иначе </ внутри JSON закроет тег script раньше времени
        return jsonMapper.writeValueAsString(posting).replace("</", "<\\/");
    }

    private String description(Vacancy vacancy) {
        StringBuilder text = new StringBuilder(2_000);
        text.append("<p><strong>").append(escape(vacancy.getCompany()))
                .append("</strong> ищет в команду разработчика. Мы делаем сервисы, которыми пользуются миллионы людей.</p>")
                .append("<p><strong>Обязанности:</strong></p><ul>");
        for (String duty : DUTIES) {
            text.append("<li>").append(duty).append(";</li>");
        }
        text.append("</ul><p><strong>Условия:</strong></p><ul>");
        for (String condition : CONDITIONS) {
            text.append("<li>").append(condition).append(";</li>");
        }
        text.append("</ul>");
        if (vacancy.getRequirements() != null) {
            text.append("<p>").append(escape(vacancy.getRequirements())).append("</p>");
        }
        return text.toString();
    }

    private void appendHeader(StringBuilder html) {
        html.append("<div class=\"supernova-navi\"><ul>");
        for (int i = 0; i < 30; i++) {
            html.append("<li class=\"supernova-navi-item\"><a class=\"supernova-link\" data-qa=\"mainmenu_")
                    .append(i).append("\" href=\"/section/").append(i).append("\">")
                    .append(MENU[i % MENU.length]).append("</a></li>");
        }
        html.append("</ul></div>");
    }

    private void appendRelated(StringBuilder html, Vacancy vacancy) {
        html.append("<div class=\"related-vacancies\"><h2>Похожие вакансии</h2>");
        long base = 130_000_000L + Math.abs((long) vacancy.getId().hashCode() % 1_000_000L);
        for (int i = 0; i < 25; i++) {
            html.append("<div class=\"vacancy-card\" data-qa=\"vacancy-serp__vacancy\">")
                    .append("<a class=\"serp-item__title\" href=\"https://hh.ru/vacancy/").append(base + i)
                    .append("?from=related\">").append(escape(vacancy.getTitle())).append(" ").append(i + 1)
                    .append("</a><div class=\"vacancy-card__company\">").append(escape(vacancy.getCompany()))
                    .append("</div><div class=\"vacancy-card__city\">").append(escape(vacancy.getCity()))
                    .append("</div><div class=\"vacancy-card__snippet\">")
                    .append(DUTIES[i % DUTIES.length]).append(", ").append(CONDITIONS[i % CONDITIONS.length])
                    .append("</div></div>");
        }
        html.append("</div>");
    }

    private void appendFooter(StringBuilder html) {
        html.append("<footer class=\"footer\"><div class=\"footer-columns\">");
        for (int i = 0; i < 40; i++) {
            html.append("<a class=\"footer-link\" href=\"/info/").append(i).append("\">")
                    .append(MENU[i % MENU.length]).append(" ").append(i).append("</a>");
        }
        html.append("</div><p>© 2026. Все права защищены.</p></footer>");
    }

    private void appendState(StringBuilder html, Vacancy vacancy) {
        html.append("<script>window.__INITIAL_STATE__={\"vacancyId\":\"").append(vacancy.getId())
                .append("\",\"experiments\":[");
        for (int i = 0; i < 300; i++) {
            if (i > 0) {
                html.append(',');
            }
            html.append("{\"name\":\"exp_").append(i).append("\",\"group\":\"g").append(i % 7)
                    .append("\",\"enabled\":").append(i % 3 == 0).append("}");
        }
        html.append("]};</script>");
    }

    // неразрывные пробелы, как на hh.ru
    private static String hhSpaces(String text) {
        return DIGIT_SPACE.matcher(text).replaceAll("$1 $2").replace(" ₽", " ₽");
    }

    private static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
