package krawler;

import java.util.Random;

/** Plays whole runs with the bot at normal health and reports how far each got. Not a test. */
class SimRuns {
    public static void main(String[] a) {
        int runs = Integer.parseInt(a[0]);
        int[] reached = new int[Run.STAGES + 1];
        int stuck = 0;
        for (int i = 0; i < runs; i++) {
            CatType cat = CatType.values()[i % 2];
            Game game = new Game(new Random(i));
            game.start(cat, 1000 + i);
            Bot bot = new Bot(cat);
            StringBuilder line = new StringBuilder();
            int lastStage = -1;
            double t = 0, since = 0;
            for (; since < 300 && game.screen != Game.Screen.DEAD && game.screen != Game.Screen.WON; t += 1.0 / 60) {
                since += 1.0 / 60;
                Input in = bot.step(game, 1.0 / 60);
                game.step(in, 1.0 / 60);
                in.endStep();
                if (game.run.stage != lastStage) {
                    since = 0;
                    lastStage = game.run.stage;
                    line.append(String.format(" s%d@%s(lv%d,%di)", lastStage + 1, Run.clock(game.run.time), game.run.level, game.run.itemTotal()));
                }
            }
            Run run = game.run;
            int got = game.screen == Game.Screen.WON ? Run.STAGES : run.stage;
            if (since >= 300) {
                stuck++;
                World w = game.world;
                Player p = w.player;
                int px = Level.cell(p.centerX()), py = Level.cell(p.bottom() - 1);
                System.out.println(cat.name + " " + run.seedText() + ": the bot got lost on stage " + (run.stage + 1)
                        + " flap=" + w.flap.state + String.format(" %.2f", w.flap.charge) + " boss=" + w.bossAlive()
                        + " cat=" + px + "," + py + " " + p.state + " flapAt=" + w.level.exitX + "," + w.level.exitY
                        + " reach=" + Reach.canReach(w.level, px, py, w.level.exitX, w.level.exitY)
                        + (w.boss != null ? " bossAt=" + Level.cell(w.boss.centerX()) + "," + Level.cell(w.boss.centerY()) : "")
                        + " ropes=" + run.ropes + " bombs=" + run.bombs);
                continue;
            }
            reached[got]++;
            System.out.printf("%s %s: %s at %s, lv %d, %d items, %d kills, killed by %s;%s%n", cat.name, run.seedText(),
                    game.screen == Game.Screen.WON ? "WON" : "died on stage " + (run.stage + 1), Run.clock(run.time), run.level,
                    run.itemTotal(), run.kills, run.cause, line);
        }
        StringBuilder sum = new StringBuilder("runs that died on stage:");
        for (int s = 0; s < Run.STAGES; s++) {
            sum.append(' ').append(s + 1).append('=').append(reached[s]);
        }
        System.out.println(sum + " won=" + reached[Run.STAGES] + " (bot lost its way in " + stuck + ")");
    }
}
