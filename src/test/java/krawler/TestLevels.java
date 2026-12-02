package krawler;

/** Builds small hand-drawn levels for tests. */
final class TestLevels {
    /**
     * '#' dirt, 'B' bedrock, '.' air, 'H' ladder, '^' spikes, 'S' where the cat starts,
     * 'E' the exit door. The map is wrapped in bedrock.
     */
    static Level parse(String... rows) {
        int w = rows[0].length() + 2, h = rows.length + 2;
        Level level = new Level(w, h, Theme.MINES, 1);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                level.set(x, y, Tile.BEDROCK);
            }
        }
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                char c = rows[y].charAt(x);
                byte t = switch (c) {
                    case '#' -> Tile.DIRT;
                    case 'B' -> Tile.BEDROCK;
                    case 'H' -> Tile.LADDER;
                    case '^' -> Tile.SPIKES;
                    default -> Tile.AIR;
                };
                level.set(x + 1, y + 1, t);
                if (c == 'S') {
                    level.entryX = x + 1;
                    level.entryY = y + 1;
                } else if (c == 'E') {
                    level.exitX = x + 1;
                    level.exitY = y + 1;
                }
            }
        }
        level.changed.clear();
        return level;
    }

    static World world(CatType cat, String... rows) {
        return new World(new Run(cat, 1), parse(rows));
    }

    /** Runs the world for some seconds with these buttons held. */
    static void hold(World world, double seconds, Input.Button... buttons) {
        Input in = new Input();
        for (Input.Button b : buttons) {
            in.set(b, true);
        }
        for (double t = 0; t < seconds; t += 1.0 / 60) {
            world.step(in, 1.0 / 60);
            in.endStep();
        }
    }

    private TestLevels() {}
}
