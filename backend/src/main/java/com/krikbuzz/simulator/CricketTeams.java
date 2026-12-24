package com.krikbuzz.simulator;

import java.util.List;

public final class CricketTeams {

    private CricketTeams() {}

    public static final String TEAM_A = "India";
    public static final String TEAM_A_SHORT = "IND";
    public static final String TEAM_B = "Australia";
    public static final String TEAM_B_SHORT = "AUS";

    public static final List<String> INDIA_BATTERS = List.of(
            "Rohit Sharma",
            "Yashasvi Jaiswal",
            "Virat Kohli",
            "Suryakumar Yadav",
            "Hardik Pandya",
            "Rishabh Pant",
            "Ravindra Jadeja",
            "Axar Patel",
            "Arshdeep Singh",
            "Jasprit Bumrah",
            "Kuldeep Yadav"
    );

    public static final List<String> INDIA_BOWLERS = List.of(
            "Jasprit Bumrah",
            "Arshdeep Singh",
            "Hardik Pandya",
            "Kuldeep Yadav",
            "Axar Patel",
            "Ravindra Jadeja"
    );

    public static final List<String> AUS_BATTERS = List.of(
            "Travis Head",
            "Mitchell Marsh",
            "Glenn Maxwell",
            "Marcus Stoinis",
            "Tim David",
            "Josh Inglis",
            "Matthew Wade",
            "Pat Cummins",
            "Mitchell Starc",
            "Adam Zampa",
            "Josh Hazlewood"
    );

    public static final List<String> AUS_BOWLERS = List.of(
            "Mitchell Starc",
            "Josh Hazlewood",
            "Pat Cummins",
            "Adam Zampa",
            "Marcus Stoinis",
            "Glenn Maxwell"
    );
}
