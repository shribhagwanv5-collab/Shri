package com.example.data

import com.example.model.FantasyAthlete
import com.example.model.FantasyContestItem
import com.example.model.FantasyLeaderboardRow
import com.example.model.FantasyMatchInfo
import com.example.model.FantasyPlayMode
import com.example.model.FantasySport
import com.example.model.LiveFeedEvent
import kotlin.random.Random

object FantasyCatalog {

    fun rosterFor(sport: FantasySport): List<FantasyAthlete> = when (sport) {
        FantasySport.CRICKET -> cricketRoster
        FantasySport.FOOTBALL -> footballRoster
        FantasySport.BGMI -> bgmiRoster
        FantasySport.VALORANT -> valorantRoster
        FantasySport.FREE_FIRE -> freeFireRoster
    }

    fun matchInfoFor(sport: FantasySport, mode: FantasyPlayMode): FantasyMatchInfo = when (sport) {
        FantasySport.CRICKET -> when (mode) {
            FantasyPlayMode.FULL_MATCH -> FantasyMatchInfo(
                sport = sport,
                mode = mode,
                leagueName = "Asia Cup 2026 • Super 4",
                matchTitle = "INDIA vs PAKISTAN",
                teamA = "IND",
                teamB = "PAK",
                scoreA = "142/3 (15.2)",
                scoreB = "Yet to Bat",
                phaseClock = "1st Inn • 15.2 Ov",
                venueAndConditionsTitle = "Dubai Intl Stadium • Pitch & Weather",
                pitchOrMapReport = "Pace-friendly hard track early, true bounce for stroke-makers (Avg 1st Inn: 174). Heavy evening dew expected in 2nd innings aiding chasers & spinners gripping slower cutters.",
                previousMatchData = "Last 5 H2H: IND won 4, PAK won 1. Top fantasy scorers last match: V. Kohli (112 pts), J. Bumrah (98 pts), H. Pandya (86 pts).",
                liveSituationBanner = "PRE-MATCH & LIVE SYNC • Ball-by-Ball Points Active"
            )
            FantasyPlayMode.SECOND_INNINGS -> FantasyMatchInfo(
                sport = sport,
                mode = mode,
                leagueName = "2nd Innings Chase • Target 186",
                matchTitle = "PAK CHASING 186 vs IND",
                teamA = "IND",
                teamB = "PAK",
                scoreA = "185/5 (20.0)",
                scoreB = "48/1 (5.2)",
                phaseClock = "2nd Inn Chase • 14.4 Ov left",
                venueAndConditionsTitle = "2nd Innings Dew & Chase Report",
                pitchOrMapReport = "Heavy dew on outfield makes gripping difficult for spinners; ball skids cleanly onto bat. Death bowlers with yorkers & top-order chasers earn 1.4x higher fantasy conversion.",
                previousMatchData = "Recent 2nd-Inn chases at Dubai: Chasing teams won 6 of last 8. Bumrah (3/19) & Babar (68*) dominated 2nd innings.",
                liveSituationBanner = "2ND INNINGS LIVE • Pick 7 Chase & Death Specialists"
            )
            FantasyPlayMode.LIVE_FIVE_OVER -> FantasyMatchInfo(
                sport = sport,
                mode = mode,
                leagueName = "5-Over Live Blitz • Overs 16–20",
                matchTitle = "DEATH OVERS BLITZ: IND vs PAK",
                teamA = "IND",
                teamB = "PAK",
                scoreA = "148/4 (15.4)",
                scoreB = "Target Loading",
                phaseClock = "5-Over Window • 26 Balls Left",
                venueAndConditionsTitle = "Death Overs Pitch & Strike Report",
                pitchOrMapReport = "Slog-overs window (Ov 16–20): Boundary frequency spikes 2.3x, wicket probability +38%. Prioritize finishers (Suryakumar, Hardik) and death-over yorker specialists (Bumrah, Shaheen).",
                previousMatchData = "Last 5 matches Overs 16–20 avg: 56 runs & 2.6 wickets. Strike Rate >185 batters + death bowlers deliver 65% of Blitz points.",
                liveSituationBanner = "5-OVER LIVE BLITZ ⚡ • 4-Player Fast Squad • Instant Settlement"
            )
        }

        FantasySport.FOOTBALL -> when (mode) {
            FantasyPlayMode.FULL_MATCH -> FantasyMatchInfo(
                sport = sport,
                mode = mode,
                leagueName = "UEFA Champions League • QF",
                matchTitle = "REAL MADRID vs MAN CITY",
                teamA = "RMA",
                teamB = "MCI",
                scoreA = "1",
                scoreB = "1",
                phaseClock = "Live • 54'",
                venueAndConditionsTitle = "Santiago Bernabeu • Tactical Report",
                pitchOrMapReport = "Fast slick turf with high-press midfield battles. Wingbacks & box-to-box creators rack up Key Passes + Tackles + Shots on Target.",
                previousMatchData = "Last 4 UCL meetings produced 17 goals (4.25/match). Haaland (84 avg pts), Bellingham (82 avg pts), Vinicius Jr (79 avg pts).",
                liveSituationBanner = "LIVE GOAL & TACKLE ENGINE • Minute-by-Minute Points"
            )
            FantasyPlayMode.SECOND_INNINGS -> FantasyMatchInfo(
                sport = sport,
                mode = mode,
                leagueName = "2nd Half Live Fantasy • 46'–90'",
                matchTitle = "2ND HALF: REAL MADRID vs MAN CITY",
                teamA = "RMA",
                teamB = "MCI",
                scoreA = "1",
                scoreB = "1",
                phaseClock = "2nd Half • 58'",
                venueAndConditionsTitle = "2nd Half Fatigue & Counter-Attack Report",
                pitchOrMapReport = "High defensive lines open counter-attack lanes after 60'. Pace wingers and set-piece takers spike goal-assist equity.",
                previousMatchData = "68% of UCL knockout goals between these sides came in the 2nd half. Vinicius & Foden lead 2nd-half xG.",
                liveSituationBanner = "2ND HALF MODE 🔄 • Pick 7 Impact Substitutes & Attackers"
            )
            FantasyPlayMode.LIVE_FIVE_OVER -> FantasyMatchInfo(
                sport = sport,
                mode = mode,
                leagueName = "Final 15 Mins Blitz • 75'–90+'",
                matchTitle = "CLUTCH TIME BLITZ: RMA vs MCI",
                teamA = "RMA",
                teamB = "MCI",
                scoreA = "2",
                scoreB = "2",
                phaseClock = "Clutch Window • 78'",
                venueAndConditionsTitle = "Late-Game Penalty & Shot Zone",
                pitchOrMapReport = "All-out attack phase: Goalkeeper saves, corners won, and stoppage-time strikers earn double urgency bonus.",
                previousMatchData = "Real Madrid scored 4 stoppage-time goals in last 6 home UCL nights; Haaland leads shots-inside-box.",
                liveSituationBanner = "FINAL 15m BLITZ ⚡ • 4-Player Fast Squad"
            )
        }

        FantasySport.BGMI -> FantasyMatchInfo(
            sport = sport,
            mode = FantasyPlayMode.FULL_MATCH,
            leagueName = "BGIS Pro Series Finals • Match 4",
            matchTitle = "SOUL vs GODLIKE vs TX (Erangel)",
            teamA = "SOUL",
            teamB = "GODL",
            scoreA = "Zone 5 • 28 Alive",
            scoreB = "7 Teams Left",
            phaseClock = "Erangel • Zone 5",
            venueAndConditionsTitle = "Map: Erangel (Mylta Power End-Zone)",
            pitchOrMapReport = "Open ridge south of Mylta Power favors DMR spray & vehicle cover rotations. Assaulters with high close-range headshot % + IGL zone callers dominate placement + finish points.",
            previousMatchData = "Last 3 Erangel lobbies: Team Soul avg 14 finishes/match; Jonathan (6.2 finishes/gm, 94 pts), Goblin (5.4 finishes/gm, 89 pts).",
            liveSituationBanner = "LIVE KILL & WWCD FEED • 4-Player eSports Squad"
        )

        FantasySport.VALORANT -> FantasyMatchInfo(
            sport = sport,
            mode = FantasyPlayMode.FULL_MATCH,
            leagueName = "VCT Pacific Finals • Map 3",
            matchTitle = "PRX vs GEN.G vs GE (Ascent)",
            teamA = "PRX",
            teamB = "GEN",
            scoreA = "10",
            scoreB = "9",
            phaseClock = "Round 20 • Buy Phase",
            venueAndConditionsTitle = "Map: Ascent (Defender-Sided Double-Duelist Meta)",
            pitchOrMapReport = "Mid-control & B-Main wallbangs decide Ascent. Entry Duelists (Jett/Raze) & Initiator Recon/Flash assists score high ACS + First Bloods (+12 pts) + Clutch Bonus.",
            previousMatchData = "Ascent H2H: f0rsakeN & Jinggg combined 44% First Kill rate; SkRossi averaged 248 ACS on Jett Operator rounds.",
            liveSituationBanner = "LIVE ROUND, SPIKE & ACE FEED • 5-Agent Roster"
        )

        FantasySport.FREE_FIRE -> FantasyMatchInfo(
            sport = sport,
            mode = FantasyPlayMode.FULL_MATCH,
            leagueName = "FFWS India Championship • Bermuda",
            matchTitle = "TG vs OGB vs ORANGUTAN (Bermuda)",
            teamA = "TG",
            teamB = "OGB",
            scoreA = "Safe Zone 4 • 22 Alive",
            scoreB = "Booyah Chase",
            phaseClock = "Bermuda • Peak Circle",
            venueAndConditionsTitle = "Map: Bermuda (Peak High-Ground Circle)",
            pitchOrMapReport = "Tight Peak compound finish rewards fast Gloo-Wall rushers, Sniper knockdowns (+10 pts), and Support Revives (+6 pts) leading to Booyah (+25 pts).",
            previousMatchData = "Last 4 Bermuda drops: Pahadi sniper avg 5.1 knocks; Killer & Mafia lead close-quarters MP40 eliminations.",
            liveSituationBanner = "LIVE KNOCK, REVIVE & BOOYAH ENGINE • 4-Player Squad"
        )
    }

    fun contestsFor(sport: FantasySport, mode: FantasyPlayMode): List<FantasyContestItem> {
        val effectiveMode = if (sport.supportsMidMatchModes) mode else FantasyPlayMode.FULL_MATCH
        return when (sport) {
            FantasySport.CRICKET -> when (effectiveMode) {
                FantasyPlayMode.FULL_MATCH -> listOf(
                    FantasyContestItem("CRK-FULL-1", sport, effectiveMode, "Asia Cup Mega Grand League", "MEGA ₹10L", 49.0, 1000000.0, 250000.0, 25000, 19840, 65, 3.2),
                    FantasyContestItem("CRK-FULL-2", sport, effectiveMode, "Head-to-Head Winner Takes All", "H2H 1v1", 199.0, 360.0, 360.0, 2, 1, 50, 1.8),
                    FantasyContestItem("CRK-FULL-3", sport, effectiveMode, "Mini GL • High Win Rate", "TOP 40% WIN", 25.0, 50000.0, 10000.0, 2500, 1890, 40, 2.5)
                )
                FantasyPlayMode.SECOND_INNINGS -> listOf(
                    FantasyContestItem("CRK-2ND-1", sport, effectiveMode, "2nd Innings Chase Jackpot", "2ND INN 🔄", 39.0, 250000.0, 60000.0, 8000, 5420, 60, 2.8),
                    FantasyContestItem("CRK-2ND-2", sport, effectiveMode, "Chase Master 10-Spot Pool", "LOW COMP", 99.0, 880.0, 500.0, 10, 7, 30, 2.4)
                )
                FantasyPlayMode.LIVE_FIVE_OVER -> listOf(
                    FantasyContestItem("CRK-5OV-1", sport, effectiveMode, "5-Over Death Blitz Pool", "FAST ⚡", 29.0, 100000.0, 25000.0, 4000, 3120, 55, 2.6),
                    FantasyContestItem("CRK-5OV-2", sport, effectiveMode, "Power Slog 1v1 Instant", "INSTANT PAY", 149.0, 270.0, 270.0, 2, 1, 50, 1.8)
                )
            }
            FantasySport.FOOTBALL -> when (effectiveMode) {
                FantasyPlayMode.FULL_MATCH -> listOf(
                    FantasyContestItem("FB-FULL-1", sport, effectiveMode, "UCL Knockout Grand Pool", "UCL MEGA", 49.0, 500000.0, 125000.0, 12000, 9100, 60, 3.0),
                    FantasyContestItem("FB-FULL-2", sport, effectiveMode, "Goal Scorers H2H Clash", "H2H 1v1", 149.0, 270.0, 270.0, 2, 1, 50, 1.8)
                )
                FantasyPlayMode.SECOND_INNINGS -> listOf(
                    FantasyContestItem("FB-2H-1", sport, effectiveMode, "2nd Half Tactical Surge", "2ND HALF", 35.0, 120000.0, 30000.0, 4500, 3210, 55, 2.7)
                )
                FantasyPlayMode.LIVE_FIVE_OVER -> listOf(
                    FantasyContestItem("FB-15M-1", sport, effectiveMode, "Stoppage-Time Clutch Blitz", "CLUTCH ⚡", 25.0, 60000.0, 15000.0, 3000, 2410, 50, 2.5)
                )
            }
            FantasySport.BGMI -> listOf(
                FantasyContestItem("BGMI-1", sport, effectiveMode, "BGIS Erangel WWCD Grand Pool", "ESPORTS 🎮", 39.0, 300000.0, 75000.0, 10000, 7820, 60, 3.1),
                FantasyContestItem("BGMI-2", sport, effectiveMode, "Finishes & Chicken Dinner H2H", "4v4 CLASH", 99.0, 180.0, 180.0, 2, 1, 50, 1.8)
            )
            FantasySport.VALORANT -> listOf(
                FantasyContestItem("VAL-1", sport, effectiveMode, "VCT Ascent Spike & Clutch Pool", "VCT PRO 🎯", 49.0, 250000.0, 60000.0, 6500, 4910, 58, 3.0),
                FantasyContestItem("VAL-2", sport, effectiveMode, "First-Blood Duelist 1v1", "1v1 DUEL", 149.0, 270.0, 270.0, 2, 1, 50, 1.8)
            )
            FantasySport.FREE_FIRE -> listOf(
                FantasyContestItem("FF-1", sport, effectiveMode, "FFWS Bermuda Booyah Cup", "BOOYAH 🔥", 29.0, 200000.0, 50000.0, 8500, 6730, 62, 2.9),
                FantasyContestItem("FF-2", sport, effectiveMode, "Rush Squad Head-to-Head", "H2H 1v1", 79.0, 145.0, 145.0, 2, 1, 50, 1.8)
            )
        }
    }

    fun initialFeedFor(sport: FantasySport, mode: FantasyPlayMode): List<LiveFeedEvent> = when (sport) {
        FantasySport.CRICKET -> listOf(
            LiveFeedEvent("C0", "6", "Virat Kohli lofts Shaheen over long-on for a massive SIX!", "Kohli +14 pts", "CRK_1", 14.0, true, if (mode == FantasyPlayMode.SECOND_INNINGS) "5.1 Ov" else "15.1 Ov"),
            LiveFeedEvent("C1", "4", "Suryakumar Yadav scoops fine leg for FOUR!", "SKY +9 pts", "CRK_4", 9.0, false, if (mode == FantasyPlayMode.SECOND_INNINGS) "4.6 Ov" else "14.6 Ov"),
            LiveFeedEvent("C2", "W", "Jasprit Bumrah clean bowls opener with 144 kmph yorker!", "Bumrah +29 pts", "CRK_6", 29.0, true, if (mode == FantasyPlayMode.SECOND_INNINGS) "4.3 Ov" else "14.2 Ov"),
            LiveFeedEvent("C3", "1", "Hardik Pandya rotates strike cleanly to deep cover", "Pandya +2 pts", "CRK_3", 2.0, false, "14.1 Ov")
        )
        FantasySport.FOOTBALL -> listOf(
            LiveFeedEvent("F0", "⚽ GOAL", "Vinicius Jr cuts inside and curls into top-right corner!", "Vinicius +40 pts • Bellingham Assist +20", "FB_1", 40.0, true, "53'"),
            LiveFeedEvent("F1", "🎯 SHOT", "Erling Haaland header saved brilliantly at point-blank!", "Haaland +6 pts • Ederson +12 pts", "FB_2", 6.0, false, "49'"),
            LiveFeedEvent("F2", "🛡️ TACKLE", "Rodri wins crucial midfield interception & key pass", "Rodri +8 pts", "FB_4", 8.0, false, "46'")
        )
        FantasySport.BGMI -> listOf(
            LiveFeedEvent("B0", "💥 FINISH", "Jonathan wipes 3 players in Mylta compound with M416 spray!", "Jonathan +28 pts", "BGMI_1", 28.0, true, "Zone 5"),
            LiveFeedEvent("B1", "🎯 KNOCK", "Goblin tags rotating buggy with Mini-14 headshot!", "Goblin +14 pts", "BGMI_2", 14.0, false, "Zone 4"),
            LiveFeedEvent("B2", "🩺 REVIVE", "Manya pulls off clutch smoke revive + zone rotation", "Manya +12 pts", "BGMI_3", 12.0, false, "Zone 4")
        )
        FantasySport.VALORANT -> listOf(
            LiveFeedEvent("V0", "🎯 CLUTCH", "f0rsakeN wins 1v3 post-plant on B-Site with Sheriff + Ghost!", "f0rsakeN +32 pts", "VAL_1", 32.0, true, "Rd 19"),
            LiveFeedEvent("V1", "⚡ FIRST KILL", "SkRossi hits crisp mid-catwalk Jett Operator pick!", "SkRossi +18 pts", "VAL_2", 18.0, true, "Rd 18"),
            LiveFeedEvent("V2", "💣 PLANT", "t3xture plants Spike & secures 2 entry kills", "t3xture +20 pts", "VAL_3", 20.0, false, "Rd 17")
        )
        FantasySport.FREE_FIRE -> listOf(
            LiveFeedEvent("FF0", "🔥 TRIPLE", "Pahadi lands 3 consecutive AWM headshots from Peak roof!", "Pahadi +30 pts", "FF_1", 30.0, true, "Zone 4"),
            LiveFeedEvent("FF1", "🧱 GLOO RUSH", "Killer breaks enemy gloo-wall and wipes duo with MP40!", "Killer +22 pts", "FF_2", 22.0, true, "Zone 3"),
            LiveFeedEvent("FF2", "🩺 ASSIST", "Mafia clutches team heal & zone survival bonus", "Mafia +11 pts", "FF_3", 11.0, false, "Zone 3")
        )
    }

    fun generateNextLiveEvent(
        sport: FantasySport,
        roster: List<FantasyAthlete>,
        stepIndex: Int
    ): LiveFeedEvent {
        val idSuffix = "${System.currentTimeMillis()}_$stepIndex"
        val picked = roster[Random.nextInt(roster.size)]
        return when (sport) {
            FantasySport.CRICKET -> {
                val outcomes = listOf(
                    Triple("6", "${picked.name} launches a towering SIX over deep mid-wicket!", 14.0) to true,
                    Triple("4", "${picked.name} threads the gap through covers for FOUR!", 9.0) to false,
                    Triple("W", "${picked.name} strikes! Clean timber / sharp catch in the deep!", 27.0) to true,
                    Triple("2", "${picked.name} sprints hard between wickets for 2 runs", 3.0) to false,
                    Triple("1", "${picked.name} pushes to long-on for a quick single", 2.0) to false,
                    Triple("DOT", "Tight yorker — dot ball pressure builds (+2 Bowl pts)", 2.0) to false
                )
                val (triple, major) = outcomes[Random.nextInt(outcomes.size)]
                val ov = 15 + ((stepIndex / 6) % 5)
                val ball = (stepIndex % 6) + 1
                LiveFeedEvent(
                    id = "EV_$idSuffix",
                    badge = triple.first,
                    headline = triple.second,
                    pointsImpact = "${picked.name} +${triple.third.toInt()} pts",
                    athleteId = picked.id,
                    pointsDelta = triple.third,
                    isMajor = major,
                    clockLabel = "$ov.$ball Ov"
                )
            }
            FantasySport.FOOTBALL -> {
                val outcomes = listOf(
                    Triple("⚽ GOAL", "${picked.name} smashes it into the net! Massive fantasy surge!", 38.0) to true,
                    Triple("🎯 ASSIST", "${picked.name} delivers a pinpoint through-ball assist!", 22.0) to true,
                    Triple("🛡️ SAVE", "${picked.name} completes crucial tackle & interception", 9.0) to false,
                    Triple("🔥 SOT", "${picked.name} tests keeper with curling shot on target", 11.0) to false
                )
                val (triple, major) = outcomes[Random.nextInt(outcomes.size)]
                val min = 55 + (stepIndex % 35)
                LiveFeedEvent(
                    id = "EV_$idSuffix",
                    badge = triple.first,
                    headline = triple.second,
                    pointsImpact = "${picked.name} +${triple.third.toInt()} pts",
                    athleteId = picked.id,
                    pointsDelta = triple.third,
                    isMajor = major,
                    clockLabel = "$min'"
                )
            }
            FantasySport.BGMI -> {
                val outcomes = listOf(
                    Triple("💥 WWCD", "${picked.name}'s squad clutches final circle Chicken Dinner!", 34.0) to true,
                    Triple("🎯 FINISH", "${picked.name} confirms 2 close-range AKM finishes!", 18.0) to true,
                    Triple("🚗 ROTATE", "${picked.name} secures Zone 6 compound survival points", 10.0) to false,
                    Triple("💣 NADE", "${picked.name} lands cooking frag grenade knockdown!", 16.0) to false
                )
                val (triple, major) = outcomes[Random.nextInt(outcomes.size)]
                LiveFeedEvent(
                    id = "EV_$idSuffix",
                    badge = triple.first,
                    headline = triple.second,
                    pointsImpact = "${picked.name} +${triple.third.toInt()} pts",
                    athleteId = picked.id,
                    pointsDelta = triple.third,
                    isMajor = major,
                    clockLabel = "Zone ${(stepIndex % 4) + 5}"
                )
            }
            FantasySport.VALORANT -> {
                val outcomes = listOf(
                    Triple("🏆 ACE", "${picked.name} pulls off an INSANE 4K/Ace round hold!", 35.0) to true,
                    Triple("⚡ FB", "${picked.name} wins opening duel for First Blood!", 16.0) to true,
                    Triple("💣 DEFUSE", "${picked.name} sticks half-second ninja defuse!", 22.0) to true,
                    Triple("🎯 ASSIST", "${picked.name} sets up team wipe with flash assist", 9.0) to false
                )
                val (triple, major) = outcomes[Random.nextInt(outcomes.size)]
                LiveFeedEvent(
                    id = "EV_$idSuffix",
                    badge = triple.first,
                    headline = triple.second,
                    pointsImpact = "${picked.name} +${triple.third.toInt()} pts",
                    athleteId = picked.id,
                    pointsDelta = triple.third,
                    isMajor = major,
                    clockLabel = "Rd ${18 + (stepIndex % 7)}"
                )
            }
            FantasySport.FREE_FIRE -> {
                val outcomes = listOf(
                    Triple("👑 BOOYAH", "${picked.name} clutches final 1v2 for BOOYAH victory!", 36.0) to true,
                    Triple("🎯 HEADSHOT", "${picked.name} hits rapid one-tap Desert Eagle headshot!", 20.0) to true,
                    Triple("🧱 RUSH", "${picked.name} eliminates flanking rusher in safe zone", 12.0) to false,
                    Triple("🩺 REVIVE", "${picked.name} deploys gloo cover & revives teammate", 9.0) to false
                )
                val (triple, major) = outcomes[Random.nextInt(outcomes.size)]
                LiveFeedEvent(
                    id = "EV_$idSuffix",
                    badge = triple.first,
                    headline = triple.second,
                    pointsImpact = "${picked.name} +${triple.third.toInt()} pts",
                    athleteId = picked.id,
                    pointsDelta = triple.third,
                    isMajor = major,
                    clockLabel = "Circle ${(stepIndex % 3) + 4}"
                )
            }
        }
    }

    fun rivalLeaderboardFor(sport: FantasySport, baseUserScore: Double?): List<FantasyLeaderboardRow> {
        val capName = when (sport) {
            FantasySport.CRICKET -> "V. Kohli (2x)"
            FantasySport.FOOTBALL -> "Vinicius Jr (2x)"
            FantasySport.BGMI -> "Jonathan (2x)"
            FantasySport.VALORANT -> "f0rsakeN (2x)"
            FantasySport.FREE_FIRE -> "Pahadi (2x)"
        }
        val capAlt = when (sport) {
            FantasySport.CRICKET -> "J. Bumrah (2x)"
            FantasySport.FOOTBALL -> "E. Haaland (2x)"
            FantasySport.BGMI -> "Goblin (2x)"
            FantasySport.VALORANT -> "SkRossi (2x)"
            FantasySport.FREE_FIRE -> "Killer (2x)"
        }
        val rows = mutableListOf(
            FantasyLeaderboardRow(1, "AaravPro_99", "T1", capName, 488.5, "₹2,50,000", false),
            FantasyLeaderboardRow(2, "VikramKing", "T2", capAlt, 462.0, "₹75,000", false),
            FantasyLeaderboardRow(3, "RohanFantasy", "T1", capName, 439.5, "₹30,000", false),
            FantasyLeaderboardRow(4, "GamerSniper", "T3", capAlt, 412.0, "₹12,000", false)
        )
        if (baseUserScore != null) {
            rows.add(FantasyLeaderboardRow(0, "YOU (Live Squad)", "MY", "Live C/VC", baseUserScore, "Tracking", true))
        }
        return rows.sortedByDescending { it.points }.mapIndexed { index, row ->
            val prize = when (index) {
                0 -> "🥇 ₹2,50,000"
                1 -> "🥈 ₹75,000"
                2 -> "🥉 ₹30,000"
                3 -> "₹12,000"
                else -> "₹2,500"
            }
            row.copy(rank = index + 1, prizeText = prize)
        }
    }

    private val cricketRoster = listOf(
        FantasyAthlete("CRK_1", "Virat Kohli", "IND", "Batsman", "BAT", 10.5, 96.4, "82, 54*, 91, 45, 76", "HOT 🔥", 88, 64.0, "52*(31) • 4x4 2x6"),
        FantasyAthlete("CRK_2", "Rohit Sharma", "IND", "Batsman", "BAT", 10.0, 84.0, "48, 67, 19, 72, 34", "HOT 🔥", 80, 44.0, "34(19) • 4x4 2x6"),
        FantasyAthlete("CRK_3", "Hardik Pandya", "IND", "All-Rounder", "AR", 9.5, 86.2, "38*+2W, 24+1W, 45", "HOT 🔥", 79, 52.0, "26*(13) + 1 Wkt"),
        FantasyAthlete("CRK_4", "Suryakumar Yadav", "IND", "Batsman", "BAT", 9.5, 88.5, "64*(28), 49, 71, 22", "HOT 🔥", 82, 58.0, "46*(21) • SR 219"),
        FantasyAthlete("CRK_5", "Rishabh Pant", "IND", "Wicket-Keeper", "WK", 9.0, 72.0, "42+2Ct, 28, 55, 18", "STEADY ✅", 65, 32.0, "22(14) + 1 Stumping"),
        FantasyAthlete("CRK_6", "Jasprit Bumrah", "IND", "Bowler", "BOWL", 9.5, 99.1, "3/18, 2/14, 4/21, 2/19", "HOT 🔥", 94, 74.0, "3.0-0-16-2 (Econ 5.3)"),
        FantasyAthlete("CRK_7", "Axar Patel", "IND", "All-Rounder", "AR", 8.5, 74.5, "2/22+18, 1/24+29, 2/19", "STEADY ✅", 61, 38.0, "1/21 + 14* runs"),
        FantasyAthlete("CRK_8", "Arshdeep Singh", "IND", "Bowler", "BOWL", 8.5, 78.2, "2/24, 3/29, 1/21, 2/26", "STEADY ✅", 66, 46.0, "2 Wkts (Powerplay)"),
        FantasyAthlete("CRK_9", "Babar Azam", "PAK", "Batsman", "BAT", 10.0, 81.3, "68*, 44, 52, 16, 73", "HOT 🔥", 73, 38.0, "28(22) • 4x4"),
        FantasyAthlete("CRK_10", "Mohammad Rizwan", "PAK", "Wicket-Keeper", "WK", 9.0, 75.8, "51, 39+1Ct, 44, 29", "STEADY ✅", 64, 34.0, "24(19) + 1 Catch"),
        FantasyAthlete("CRK_11", "Shaheen Afridi", "PAK", "Bowler", "BOWL", 9.0, 85.4, "3/27, 2/22, 1/31, 3/24", "HOT 🔥", 77, 54.0, "2/24 (Death Overs)"),
        FantasyAthlete("CRK_12", "Shadab Khan", "PAK", "All-Rounder", "AR", 8.5, 68.4, "24+1W, 31+2W, 12+1W", "STEADY ✅", 55, 29.0, "1 Wkt + 11 runs"),
        FantasyAthlete("CRK_13", "Fakhar Zaman", "PAK", "Batsman", "BAT", 8.5, 69.0, "58, 12, 46, 8, 63", "RISKY ⚡", 48, 22.0, "16(9) • 2x6"),
        FantasyAthlete("CRK_14", "Kuldeep Yadav", "IND", "Bowler", "BOWL", 8.5, 80.6, "3/20, 2/17, 1/25, 2/22", "HOT 🔥", 69, 49.0, "2/18 in Middle Ov"),
        FantasyAthlete("CRK_15", "Haris Rauf", "PAK", "Bowler", "BOWL", 8.0, 66.5, "2/31, 1/34, 2/28, 0/36", "RISKY ⚡", 51, 28.0, "1/29 (149 kmph)")
    )

    private val footballRoster = listOf(
        FantasyAthlete("FB_1", "Vinicius Jr", "RMA", "Forward", "FWD", 10.5, 92.0, "1G+1A, 2G, 1A, 1G", "HOT 🔥", 86, 62.0, "1 Goal • 4 Dribbles"),
        FantasyAthlete("FB_2", "Erling Haaland", "MCI", "Forward", "FWD", 10.5, 95.4, "2G, 1G, 2G, 1G+1A", "HOT 🔥", 91, 48.0, "3 Shots on Target"),
        FantasyAthlete("FB_3", "Jude Bellingham", "RMA", "Midfielder", "MID", 10.0, 89.2, "1G+1A, 1G, 1A, 2G", "HOT 🔥", 84, 56.0, "1 Assist • 4 Tackles"),
        FantasyAthlete("FB_4", "Rodri", "MCI", "Midfielder", "MID", 9.0, 78.6, "1G, 92% Pass, 1A", "STEADY ✅", 70, 42.0, "64 Passes • 5 Int"),
        FantasyAthlete("FB_5", "Kylian Mbappe", "RMA", "Forward", "FWD", 10.0, 90.1, "1G, 2G, 1A, 1G", "HOT 🔥", 83, 51.0, "1 Goal • 2 Key Passes"),
        FantasyAthlete("FB_6", "Phil Foden", "MCI", "Midfielder", "MID", 9.5, 82.4, "1G+1A, 1G, 4 SOT", "HOT 🔥", 75, 44.0, "3 Key Passes • 1 SOT"),
        FantasyAthlete("FB_7", "Federico Valverde", "RMA", "Midfielder", "MID", 9.0, 77.3, "1A, 5 Tackles, 1G", "STEADY ✅", 68, 39.0, "Box-to-box • 4 Tackles"),
        FantasyAthlete("FB_8", "Kevin De Bruyne", "MCI", "Midfielder", "MID", 9.5, 84.0, "2A, 1A, 1G+1A", "HOT 🔥", 74, 46.0, "2 Big Chances Created"),
        FantasyAthlete("FB_9", "Antonio Rudiger", "RMA", "Defender", "DEF", 8.5, 69.5, "CS, 7 Clearances, 1G", "STEADY ✅", 58, 32.0, "5 Clearances • 2 Blocks"),
        FantasyAthlete("FB_10", "Josko Gvardiol", "MCI", "Defender", "DEF", 8.5, 72.1, "1G+CS, 4 Tackles", "STEADY ✅", 60, 35.0, "4 Tackles • 1 SOT"),
        FantasyAthlete("FB_11", "Dani Carvajal", "RMA", "Defender", "DEF", 8.0, 67.4, "1A, 4 Int, CS", "STEADY ✅", 52, 28.0, "3 Crosses • 3 Tackles"),
        FantasyAthlete("FB_12", "Ruben Dias", "MCI", "Defender", "DEF", 8.5, 66.0, "CS, 6 Clearances", "STEADY ✅", 50, 30.0, "6 Clearances"),
        FantasyAthlete("FB_13", "Thibaut Courtois", "RMA", "Goalkeeper", "GK", 8.5, 76.2, "6 Saves, 4 Saves, CS", "HOT 🔥", 63, 41.0, "5 Crucial Saves"),
        FantasyAthlete("FB_14", "Ederson", "MCI", "Goalkeeper", "GK", 8.0, 68.8, "3 Saves, CS, 90% Pass", "STEADY ✅", 54, 31.0, "3 Saves • Long Pass")
    )

    private val bgmiRoster = listOf(
        FantasyAthlete("BGMI_1", "Jonathan", "GODL", "Assaulter", "ASSLT", 10.5, 96.8, "7, 6, 8, 5 Finishes", "HOT 🔥", 92, 68.0, "5 Finishes • 840 Dmg"),
        FantasyAthlete("BGMI_2", "Goblin", "SOUL", "Entry Fragger", "FRAG", 10.0, 91.5, "6, 5, 7, 4 Finishes", "HOT 🔥", 87, 58.0, "4 Finishes • 720 Dmg"),
        FantasyAthlete("BGMI_3", "Manya", "SOUL", "IGL / Support", "IGL", 9.5, 83.2, "WWCD, 3 Finishes, 3 Rev", "HOT 🔥", 78, 49.0, "2 Fin + 2 Revives"),
        FantasyAthlete("BGMI_4", "Spower", "TX", "Assaulter", "ASSLT", 9.5, 85.4, "5, 6, 4, 5 Finishes", "HOT 🔥", 76, 52.0, "4 Finishes • 660 Dmg"),
        FantasyAthlete("BGMI_5", "Saumraj", "TX", "IGL / DMR", "IGL", 9.0, 77.0, "Zone Calls + 3 Finishes", "STEADY ✅", 64, 38.0, "2 Fin + Zone Bonus"),
        FantasyAthlete("BGMI_6", "Nakul", "SOUL", "Scout / Flank", "SCOUT", 9.0, 79.4, "4, 5, 3, 4 Finishes", "STEADY ✅", 69, 44.0, "3 Finishes • 510 Dmg"),
        FantasyAthlete("BGMI_7", "Admino", "GODL", "Support / Nade", "SUPP", 8.5, 75.6, "4 Fin, 2 Nade Knocks", "STEADY ✅", 61, 36.0, "2 Frag Finishes"),
        FantasyAthlete("BGMI_8", "Zgod", "GODL", "Clutch Support", "SUPP", 8.5, 72.8, "3, 4, 2 Finishes + Rev", "STEADY ✅", 57, 33.0, "2 Fin + 1 Revive"),
        FantasyAthlete("BGMI_9", "DeltaPG", "GE", "Sniper / DMR", "SNIP", 9.0, 76.2, "4 Long-Range Headshots", "RISKY ⚡", 54, 41.0, "3 Headshot Knocks"),
        FantasyAthlete("BGMI_10", "Sarang", "GE", "Assaulter", "ASSLT", 8.5, 71.0, "3, 4, 3 Finishes", "STEADY ✅", 49, 29.0, "2 Finishes"),
        FantasyAthlete("BGMI_11", "Rony", "SOUL", "Cover Fire", "SUPP", 9.0, 80.5, "4, 4, 5 Finishes", "HOT 🔥", 67, 45.0, "3 Finishes + 2 Assists"),
        FantasyAthlete("BGMI_12", "Mac", "GODL", "Flex Fragger", "FLEX", 8.0, 68.5, "2, 3, 4 Finishes", "RISKY ⚡", 42, 24.0, "1 Finish • Survival")
    )

    private val valorantRoster = listOf(
        FantasyAthlete("VAL_1", "f0rsakeN", "PRX", "Flex / Duelist", "FLEX", 10.5, 95.0, "268 ACS, 24-14, 2 Clutches", "HOT 🔥", 90, 66.0, "19 Kills • 2 Clutches"),
        FantasyAthlete("VAL_2", "SkRossi", "GE", "Jett / Op Duelist", "DUEL", 10.0, 88.6, "252 ACS, 5 First Bloods", "HOT 🔥", 82, 54.0, "16 Kills • 4 FB"),
        FantasyAthlete("VAL_3", "t3xture", "GEN", "Duelist", "DUEL", 10.0, 91.2, "274 ACS, 22-13, 3x 3K", "HOT 🔥", 85, 59.0, "18 Kills • 3 FB"),
        FantasyAthlete("VAL_4", "Jinggg", "PRX", "Raze Entry", "DUEL", 9.5, 86.4, "249 ACS, 18 Assists/Entry", "HOT 🔥", 79, 51.0, "15 Kills • 6 Assists"),
        FantasyAthlete("VAL_5", "Munchkin", "GEN", "IGL / Sentinel", "IGL", 9.0, 77.5, "198 ACS, 11 Assists, Clutch", "STEADY ✅", 65, 41.0, "12 Kills • 9 Assists"),
        FantasyAthlete("VAL_6", "Karon", "GEN", "Controller / Omen", "CTRL", 9.5, 84.1, "215 ACS, 72% KAST", "HOT 🔥", 72, 47.0, "14 Kills • 8 Smokes"),
        FantasyAthlete("VAL_7", "something", "PRX", "Sniper / Reyna", "DUEL", 9.5, 85.0, "244 ACS, 4 Op Picks", "HOT 🔥", 76, 49.0, "15 Kills • 3 FB"),
        FantasyAthlete("VAL_8", "D4v41", "PRX", "Initiator / Skye", "INIT", 9.0, 79.8, "14 Flash Assists, 76% KAST", "STEADY ✅", 68, 43.0, "11 Kills • 12 Assists"),
        FantasyAthlete("VAL_9", "Meteor", "GEN", "Sentinel / Killjoy", "SENT", 9.0, 80.3, "221 ACS, Site Lockdown", "STEADY ✅", 66, 44.0, "14 Kills • 2 Clutches"),
        FantasyAthlete("VAL_10", "Lightningfast", "GE", "Controller / Viper", "CTRL", 8.5, 73.2, "195 ACS, 2 Post-Plant Wins", "STEADY ✅", 54, 34.0, "10 Kills • 7 Assists"),
        FantasyAthlete("VAL_11", "mindfreak", "PRX", "Controller", "CTRL", 8.5, 74.9, "1v2 Clutch, 74% KAST", "STEADY ✅", 58, 36.0, "11 Kills • 8 Assists"),
        FantasyAthlete("VAL_12", "Lakia", "GEN", "Initiator / Sova", "INIT", 8.0, 69.5, "13 Recon Assists", "RISKY ⚡", 46, 30.0, "8 Kills • 10 Assists")
    )

    private val freeFireRoster = listOf(
        FantasyAthlete("FF_1", "Pahadi", "OGB", "Sniper (AWM)", "SNIP", 10.5, 94.6, "6, 5, 7 Knocks • 2x Booyah", "HOT 🔥", 91, 65.0, "5 Headshot Eliminations"),
        FantasyAthlete("FF_2", "Killer", "TG", "Primary Rusher", "RUSH", 10.0, 90.2, "7, 5, 6 Finishes (MP40)", "HOT 🔥", 85, 57.0, "4 Close-Range Finishes"),
        FantasyAthlete("FF_3", "Mafia", "TG", "Support / Bomber", "SUPP", 9.5, 82.0, "4 Finishes + 3 Gloo Saves", "HOT 🔥", 76, 46.0, "3 Finishes + 2 Revives"),
        FantasyAthlete("FF_4", "FozyAjay", "OGB", "IGL / Flanker", "IGL", 9.5, 84.5, "Booyah Calls + 4 Finishes", "HOT 🔥", 79, 50.0, "3 Fin + Placement Bonus"),
        FantasyAthlete("FF_5", "Vasiyo", "OGB", "Entry Rusher", "RUSH", 9.0, 79.1, "5, 3, 4 Finishes", "STEADY ✅", 68, 42.0, "3 Finishes • 610 Dmg"),
        FantasyAthlete("FF_6", "Delete", "TG", "Sniper / Cover", "SNIP", 9.0, 77.8, "4 Long-Range Knocks", "STEADY ✅", 64, 39.0, "3 Sniper Knocks"),
        FantasyAthlete("FF_7", "Jonty", "ORANG", "IGL / Rusher", "IGL", 9.0, 76.4, "4, 3, 4 Finishes", "STEADY ✅", 61, 37.0, "2 Finishes + Revive"),
        FantasyAthlete("FF_8", "Tonde", "ORANG", "Flanker", "FLNK", 8.5, 74.0, "4, 2, 5 Finishes", "RISKY ⚡", 55, 35.0, "3 Finishes"),
        FantasyAthlete("FF_9", "Nivesh", "TG", "Secondary Rusher", "RUSH", 8.5, 73.5, "3, 4, 3 Finishes", "STEADY ✅", 52, 31.0, "2 Finishes"),
        FantasyAthlete("FF_10", "Iconic", "OGB", "Grenadier", "NADE", 8.5, 75.2, "3 Frag Knocks + Survival", "STEADY ✅", 56, 36.0, "2 Nade Eliminations"),
        FantasyAthlete("FF_11", "Radhe", "ORANG", "Support", "SUPP", 8.0, 68.9, "2 Fin + 3 Revives", "RISKY ⚡", 44, 26.0, "1 Finish + 2 Revives"),
        FantasyAthlete("FF_12", "MrJay", "ORANG", "Assaulter", "RUSH", 8.0, 70.1, "3, 2, 3 Finishes", "RISKY ⚡", 47, 28.0, "2 Finishes")
    )
}
