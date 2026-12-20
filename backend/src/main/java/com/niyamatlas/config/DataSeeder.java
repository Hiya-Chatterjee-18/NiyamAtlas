package com.niyamatlas.config;

import com.niyamatlas.model.*;
import com.niyamatlas.repository.AuditLogRepository;
import com.niyamatlas.repository.IncidentRepository;
import com.niyamatlas.repository.KnowledgeArticleRepository;
import com.niyamatlas.repository.UserRepository;
import com.niyamatlas.service.PriorityEngine;
import com.niyamatlas.service.SlaPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Optional demo data. It only runs when DEMO_PASSWORD is set (8+ characters) and there are no users yet.
 * Knowledge-base starter articles are added whenever that table is empty.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository users;
    private final IncidentRepository incidents;
    private final AuditLogRepository audits;
    private final KnowledgeArticleRepository articles;
    private final PasswordEncoder encoder;
    private final PriorityEngine priorityEngine;
    private final String demoPassword;

    public DataSeeder(UserRepository users, IncidentRepository incidents, AuditLogRepository audits,
                      KnowledgeArticleRepository articles, PasswordEncoder encoder, PriorityEngine priorityEngine,
                      @Value("${app.seed.demo-password:}") String demoPassword) {
        this.users = users;
        this.incidents = incidents;
        this.audits = audits;
        this.articles = articles;
        this.encoder = encoder;
        this.priorityEngine = priorityEngine;
        this.demoPassword = demoPassword;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (articles.count() == 0) {
            seedArticles();
        }
        if (users.count() > 0 || demoPassword.length() < 8) {
            return;
        }
        String hash = encoder.encode(demoPassword);
        User admin = users.save(new User("Alex Morgan", "admin@niyamatlas.dev", hash, Role.ADMIN, "IT"));
        User agent = users.save(new User("David Chen", "agent@niyamatlas.dev", hash, Role.AGENT, "IT Support"));
        User employee = users.save(new User("Sarah Johnson", "employee@niyamatlas.dev", hash, Role.EMPLOYEE, "Finance"));

        seedIncident(employee, agent, "Payment gateway returns 500 error at checkout",
                "Customers see a 500 error when paying by card. Started about an hour ago.",
                "Software", Level.HIGH, Level.HIGH, Status.IN_PROGRESS, 1);
        seedIncident(employee, null, "VPN disconnects every few minutes",
                "The VPN drops and reconnects every 5 minutes while working from home.",
                "Network", Level.MEDIUM, Level.MEDIUM, Status.OPEN, 3);
        seedIncident(employee, null, "Office printer on floor 2 shows paper jam",
                "The printer reports a paper jam but nothing is stuck.",
                "Hardware", Level.LOW, Level.LOW, Status.OPEN, 5);
        log.info("Demo data created. Sign in as admin@niyamatlas.dev, agent@niyamatlas.dev or employee@niyamatlas.dev.");
    }

    private void seedIncident(User reporter, User assignee, String title, String description, String category,
                              Level impact, Level urgency, Status status, long hoursAgo) {
        Incident i = new Incident();
        i.setTitle(title);
        i.setDescription(description);
        i.setCategory(category);
        i.setImpact(impact);
        i.setUrgency(urgency);
        i.setPriority(priorityEngine.calculate(impact, urgency, title + " " + description));
        i.setStatus(status);
        i.setReporter(reporter);
        i.setAssignee(assignee);
        Instant created = Instant.now().minus(hoursAgo, ChronoUnit.HOURS);
        i.setCreatedAt(created);
        i.setResponseDeadline(created.plus(SlaPolicy.responseWindow(i.getPriority())));
        i.setResolveDeadline(created.plus(SlaPolicy.resolveWindow(i.getPriority())));
        if (assignee != null) {
            i.setFirstResponseAt(created.plus(10, ChronoUnit.MINUTES));
        }
        Incident saved = incidents.save(i);
        audits.save(new AuditLog(saved, reporter.getName(), "Reported the incident with " + saved.getPriority() + " priority"));
    }

    private void seedArticles() {
        articles.save(new KnowledgeArticle("Reset a forgotten password", "Access & accounts",
                "1. Open the sign-in page and choose 'Forgot password'.\n2. Enter your work email and follow the link.\n"
                        + "3. Choose a password of at least 12 characters.\nIf the email never arrives, check spam, then report an incident.",
                "password, login, account"));
        articles.save(new KnowledgeArticle("VPN keeps disconnecting", "Network",
                "1. Switch from Wi-Fi to a wired connection if possible.\n2. Restart the VPN client and try a different gateway.\n"
                        + "3. Update the client to the latest version.\nIf drops continue, report an incident with the time of each drop.",
                "vpn, network, remote"));
        articles.save(new KnowledgeArticle("Printer shows a paper jam but nothing is stuck", "Hardware",
                "1. Turn the printer off and wait 30 seconds.\n2. Open every tray and door and check for torn scraps.\n"
                        + "3. Clean the paper sensor with a dry cloth.\nIf the message stays, report an incident with the printer's location.",
                "printer, hardware"));
    }
}
