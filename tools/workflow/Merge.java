package workflow;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * マージ待ちの変更を、人が確かめてマージするためのスクリプト。
 * merge.cmd(Windows)か merge.sh(macOS、Linux)から、ビルドせずに実行する。
 */
public class Merge {

    private static final String REQUESTS = ".merge-requests";

    private final Path dir;
    private final BufferedReader in;
    private final PrintStream out;

    /** 元のフォルダ。worktree の中から実行しても、同じ場所になる。 */
    private Path root;

    Merge(Path dir, BufferedReader in, PrintStream out) {
        this.dir = dir;
        this.in = in;
        this.out = out;
    }

    int run() throws IOException {
        try {
            root = Path.of(git(dir, "rev-parse", "--path-format=absolute", "--git-common-dir")).getParent();
            return selectAndMerge();
        } catch (Stop stop) {
            out.println();
            out.println(stop.getMessage());
            return 1;
        }
    }

    private int selectAndMerge() throws IOException, Stop {
        List<Request> requests = readRequests();
        if (requests.isEmpty()) {
            throw new Stop("マージ待ちの変更はありません。AI に「マージできるようにして」と頼むと、ここに並びます。");
        }
        showList(requests);
        Request request = select(requests);
        if (request == null) {
            return cancel();
        }
        showDetail(request);
        if (!ask(request.target() + " にマージしますか? (y/N): ").equalsIgnoreCase("y")) {
            return cancel();
        }
        mergeToMain(request);
        out.println();
        out.println(request.target() + " にマージしました。");
        cleanUp(request);
        return 0;
    }

    private void mergeToMain(Request request) throws IOException, Stop {
        Path message = writeMessage(request);
        try {
            git(root, "merge", "-q", "--no-ff", "-F", message.toString(), request.commit());
        } finally {
            Files.delete(message);
        }
    }

    /** PR がなくても経緯を読めるように、タイトルとまとめをマージのコミットに残す。 */
    private Path writeMessage(Request request) throws IOException {
        Path message = Files.createTempFile("merge-message", ".txt");
        return Files.writeString(message, request.title() + "\n\n" + request.body() + "\n");
    }

    private void cleanUp(Request request) throws IOException, Stop {
        Path worktree = findWorktree(request.branch());
        if (worktree != null) {
            git(root, "worktree", "remove", worktree.toString());
        }
        git(root, "branch", "-d", request.branch());
        Files.delete(request.file());
        out.println("作業用のブランチとフォルダを片付けました。");
    }

    /** ブランチを開いている worktree。なければ null。 */
    private Path findWorktree(String branch) throws IOException, Stop {
        Path worktree = null;
        for (String line : git(root, "worktree", "list", "--porcelain").lines().toList()) {
            if (line.startsWith("worktree ")) {
                worktree = Path.of(line.substring("worktree ".length()));
            } else if (line.equals("branch refs/heads/" + branch)) {
                return worktree;
            }
        }
        return null;
    }

    private int cancel() {
        out.println("マージしていません。何も変えていません。");
        return 0;
    }

    private void showList(List<Request> requests) {
        out.println("マージ待ちの変更");
        for (int i = 0; i < requests.size(); i++) {
            Request request = requests.get(i);
            out.println("  %d) %s  → %s%s".formatted(i + 1, request.title(), request.target(),
                    request.results().isEmpty() ? "" : "  受け入れ条件: " + request.resultSummary()));
        }
        out.println();
    }

    private Request select(List<Request> requests) throws IOException {
        String answer = ask("番号を選んでください(やめるなら Enter): ");
        if (answer.matches("\\d{1,4}")) {
            int number = Integer.parseInt(answer);
            if (number >= 1 && number <= requests.size()) {
                return requests.get(number - 1);
            }
        }
        return null;
    }

    private void showDetail(Request request) throws IOException, Stop {
        out.println();
        out.println(request.title());
        out.println("  " + request.branch() + " → " + request.target());
        out.println("  変更: " + changeSize(request));
        out.println();
        out.println(request.humanBody());
        out.println();
    }

    private String changeSize(Request request) throws IOException, Stop {
        int files = 0;
        int added = 0;
        int deleted = 0;
        for (String line : git(root, "diff", "--numstat", request.target() + "..." + request.commit()).lines().toList()) {
            String[] columns = line.split("\t");
            files++;
            // バイナリのファイルは、行数の代わりに - が入る
            added += columns[0].equals("-") ? 0 : Integer.parseInt(columns[0]);
            deleted += columns[1].equals("-") ? 0 : Integer.parseInt(columns[1]);
        }
        return "%d ファイル(+%d -%d)".formatted(files, added, deleted);
    }

    private String ask(String question) throws IOException {
        out.print(question);
        out.flush();
        String answer = in.readLine();
        return answer == null ? "" : answer.strip();
    }

    private List<Request> readRequests() throws IOException, Stop {
        Path directory = root.resolve(REQUESTS);
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        List<Path> files;
        try (Stream<Path> stream = Files.list(directory)) {
            files = stream.filter(file -> file.toString().endsWith(".md")).sorted().toList();
        }
        List<Request> requests = new ArrayList<>();
        for (Path file : files) {
            requests.add(Request.read(file));
        }
        return requests;
    }

    private static String git(Path dir, String... args) throws IOException, Stop {
        Result result = tryGit(dir, args);
        if (result.exitCode() != 0) {
            throw new Stop("git の実行に失敗しました: git " + String.join(" ", args) + System.lineSeparator()
                    + result.output());
        }
        return result.output();
    }

    private static Result tryGit(Path dir, String... args) throws IOException {
        List<String> command = new ArrayList<>(List.of("git", "-c", "core.quotepath=false"));
        command.addAll(List.of(args));
        Process process = new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true).start();
        process.getOutputStream().close();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
        try {
            return new Result(process.waitFor(), output);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("git の終了を待てませんでした", e);
        }
    }

    private record Result(int exitCode, String output) {
    }

    /** マージせずに終える。メッセージに、理由と次にすることを書く。 */
    private static class Stop extends Exception {

        Stop(String message) {
            super(message);
        }
    }

    /** マージ待ちの変更1件。AI が .merge-requests/ に保存したまとめから読む。 */
    private record Request(Path file, String branch, String target, String commit, String title, String body) {

        private static final Pattern RESULT = Pattern.compile("(?m)^\\| *AC\\d+[^|]*\\|([^|]*)\\|");

        static Request read(Path file) throws IOException, Stop {
            String[] parts = Files.readString(file).replace("\r\n", "\n").split("(?m)^---\n", 3);
            Map<String, String> values = new HashMap<>();
            if (parts.length == 3) {
                for (String line : parts[1].split("\n")) {
                    String[] pair = line.split(":", 2);
                    if (pair.length == 2) {
                        values.put(pair[0].strip(), pair[1].strip().replaceAll("^\"|\"$", ""));
                    }
                }
            }
            for (String key : List.of("branch", "target", "commit", "title")) {
                if (values.getOrDefault(key, "").isEmpty()) {
                    throw new Stop("まとめに " + key + " がありません: " + file + System.lineSeparator()
                            + "AI に、まとめの作り直しを頼んでください。");
                }
            }
            return new Request(file, values.get("branch"), values.get("target"), values.get("commit"),
                    values.get("title"), parts[2].strip());
        }

        /** 受け入れ条件ごとの結果(「OK」「未確認」など)。チケットと spec にはない。 */
        List<String> results() {
            return RESULT.matcher(body).results().map(match -> match.group(1).strip()).toList();
        }

        String resultSummary() {
            return results().stream().filter("OK"::equals).count() + "/" + results().size() + " OK";
        }

        /** 人間向けの部分。折りたたみの AI 向けの部分を除く。 */
        String humanBody() {
            return body.split("(?m)^(---\\s+)?<details>", 2)[0].strip();
        }
    }
}
