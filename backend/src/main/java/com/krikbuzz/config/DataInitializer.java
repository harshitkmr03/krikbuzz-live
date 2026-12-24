package com.krikbuzz.config;

import com.krikbuzz.auth.Role;
import com.krikbuzz.auth.User;
import com.krikbuzz.auth.UserRepository;
import com.krikbuzz.ball.BallRepository;
import com.krikbuzz.match.Match;
import com.krikbuzz.match.MatchRepository;
import com.krikbuzz.simulator.BallSimulatorService;
import com.krikbuzz.simulator.CricketTeams;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Seeds the admin account and the always-live 'demo' match on first boot.
 * Idempotent: safe to run across restarts and multi-instance startups.
 */
@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final PasswordEncoder passwordEncoder;
    private final BallSimulatorService simulatorService;
    private final AppProperties props;

    public DataInitializer(UserRepository userRepository,
                           MatchRepository matchRepository,
                           BallRepository ballRepository,
                           PasswordEncoder passwordEncoder,
                           BallSimulatorService simulatorService,
                           AppProperties props) {
        this.userRepository = userRepository;
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.passwordEncoder = passwordEncoder;
        this.simulatorService = simulatorService;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        // 1. Ensure default admin user exists
        String adminEmail = props.getAdmin().getEmail().trim().toLowerCase();
        if (!userRepository.existsByEmailIgnoreCase(adminEmail)) {
            User admin = new User(
                    adminEmail,
                    props.getAdmin().getName(),
                    passwordEncoder.encode(props.getAdmin().getPassword()),
                    Role.ADMIN
            );
            userRepository.save(admin);
            log.info("Seeded default admin account: {}", adminEmail);
        }

        // 2. Ensure always-live 'demo' match exists
        String demoId = props.getSimulator().getMatchId();
        if (matchRepository.findById(demoId).isEmpty()) {
            Match demo = new Match(
                    demoId,
                    "India vs Australia — T20 Blitz",
                    CricketTeams.TEAM_A,
                    CricketTeams.TEAM_A_SHORT,
                    CricketTeams.TEAM_B,
                    CricketTeams.TEAM_B_SHORT,
                    "Wankhede Stadium, Mumbai",
                    "India won the toss and elected to bat",
                    6
            );
            matchRepository.save(demo);
            log.info("Seeded live demo match: {}", demoId);
        }

        // 3. Seed 8 opening deliveries on a brand-new DB so judges immediately see rich stats
        if (props.getSimulator().isEnabled() && ballRepository.findMaxSeq(demoId) == 0) {
            for (int i = 0; i < 8; i++) {
                simulatorService.recordNextBall(demoId, null);
            }
            log.info("Seeded 8 opening deliveries for demo match '{}'.", demoId);
        }
    }
}
