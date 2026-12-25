package workflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 使い捨てのリポジトリを作り、マージのスクリプトの振る舞いを確かめる。リポジトリはテストごとに別なので、並行に動かす。 */
@Execution(ExecutionMode.CONCURRENT)
class MergeTests {

    @TempDir
    Path temp;

    Path root;

    int exitCode;

    @BeforeEach
    void createRepository() throws Exception {
        root = Files.createDirectory(temp.resolve("repo"));
        git(root, "init", "-q", "-b", "main");
        git(root, "config", "user.name", "tester");
        git(root, "config", "user.email", "tester@example.invalid");
        git(root, "config", "core.autocrlf", "false");
        git(root, "config", "commit.gpgsign", "false");
        write(root.resolve(".gitignore"), ".worktrees/\n.merge-requests/\n");
        write(root.resolve("app.txt"), "最初\n");
        commitAll(root, "最初のコミット");
    }

    @Test
    void マージ待ちがなければその旨を表示する() throws Exception {
        String output = merge("");

        assertThat(output).contains("マージ待ちの変更はありません");
        assertThat(exitCode).isEqualTo(1);
    }

    @Test
    void マージ待ちの一覧にタイトルと宛先と受け入れ条件の結果を表示する() throws Exception {
        changeReady("feature/0001-coupon", "main", "feat: クーポンを差し引く - 0001", "OK", "未確認");
        changeReady("ticket/0002-tax", "main", "ticket: 税のチケットを追加 - 0002");

        String output = merge("\n");

        assertThat(output)
            .containsPattern("1\\) feat: クーポンを差し引く - 0001 +→ main +受け入れ条件: 1/2 OK")
            .containsPattern("2\\) ticket: 税のチケットを追加 - 0002 +→ main\\R");
    }

    @Test
    void 選んだ変更の内容を表示する() throws Exception {
        changeReady("feature/0001-coupon", "main", "feat: クーポンを差し引く - 0001", "OK");

        String output = merge("1\n\n");

        assertThat(output)
            .contains("feat: クーポンを差し引く - 0001", "feature/0001-coupon → main")
            .contains("1 ファイル(+2 -0)")
            .contains("クーポンの割引を足した。", "| AC1: 条件1 | OK | テスト |")
            .doesNotContain("AI 向けの文脈");
    }

    @Test
    void 確定するとマージのコミットを作りタイトルとまとめを残す() throws Exception {
        changeReady("feature/0001-coupon", "main", "feat: クーポンを差し引く - 0001", "OK");
        String before = git(root, "rev-parse", "main");
        String change = git(root, "rev-parse", "feature/0001-coupon");

        String output = merge("1\ny\n");

        assertThat(exitCode).isZero();
        assertThat(output).contains("main にマージしました");
        assertThat(git(root, "log", "-1", "--format=%P", "main")).isEqualTo(before + " " + change);
        assertThat(git(root, "log", "-1", "--format=%s", "main")).isEqualTo("feat: クーポンを差し引く - 0001");
        assertThat(git(root, "log", "-1", "--format=%b", "main"))
            .contains("## 概要", "クーポンの割引を足した。", "| AC1: 条件1 | OK | テスト |");
        assertThat(root.resolve("feature-0001-coupon.txt")).exists();
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "\n", "0\ny\n", "2\ny\n", "abc\ny\n", "1\n", "1\n\n", "1\nn\n", "1\nyes?\n" })
    void 確定しなければ何も変えない(String input) throws Exception {
        Path worktree = changeReady("feature/0001-coupon", "main", "feat: クーポンを差し引く - 0001", "OK");
        String before = git(root, "for-each-ref");

        String output = merge(input);

        assertThat(exitCode).isZero();
        assertThat(output).contains("マージしていません");
        assertThat(git(root, "for-each-ref")).isEqualTo(before);
        assertThat(git(root, "status", "--porcelain")).isEmpty();
        assertThat(requestFile("feature/0001-coupon")).exists();
        assertThat(worktree).exists();
    }

    @ParameterizedTest
    @ValueSource(strings = { "feature/0001-coupon", "ticket/0001-coupon" })
    void 実装とチケットはmainにマージしてブランチとworktreeとまとめを消す(String branch) throws Exception {
        Path worktree = changeReady(branch, "main", "タイトル - 0001");
        changeReady("feature/0002-other", "main", "別の変更 - 0002");

        merge("%d\ny\n".formatted(branch.startsWith("feature") ? 1 : 2));

        assertThat(git(root, "branch", "--list", branch)).isEmpty();
        assertThat(worktree).doesNotExist();
        assertThat(requestFile(branch)).doesNotExist();
        assertThat(git(root, "branch", "--list", "feature/0002-other")).isNotEmpty();
        assertThat(requestFile("feature/0002-other")).exists();
    }

    @Test
    void worktreeの中から実行してもマージできる() throws Exception {
        changeReady("feature/0001-coupon", "main", "feat: クーポンを差し引く - 0001");
        Path other = worktree("feature/0002-other", "main");

        mergeFrom(other, "1\ny\n");

        assertThat(root.resolve("feature-0001-coupon.txt")).exists();
    }

    @Test
    void specはfeatureにマージしてworktreeを残す() throws Exception {
        String main = git(root, "rev-parse", "main");
        Path worktree = specReady();
        String before = git(root, "rev-parse", "feature/0001-coupon");
        String change = git(root, "rev-parse", "feature/0001-coupon-spec");

        String output = merge("1\ny\n");

        assertThat(output).contains("feature/0001-coupon にマージしました");
        assertThat(git(root, "log", "-1", "--format=%P", "feature/0001-coupon")).isEqualTo(before + " " + change);
        assertThat(git(root, "rev-parse", "main")).isEqualTo(main);
        assertThat(git(root, "branch", "--list", "feature/0001-coupon-spec")).isEmpty();
        assertThat(git(worktree, "branch", "--show-current")).isEqualTo("feature/0001-coupon");
        assertThat(worktree.resolve("spec.md")).exists();
        assertThat(requestFile("feature/0001-coupon-spec")).doesNotExist();
    }

    @Test
    void 元のフォルダにコミットしていない変更があれば止まる() throws Exception {
        ready();
        write(root.resolve("app.txt"), "途中の変更\n");

        assertStopped("コミットしていない変更", root.getFileName().toString());
    }

    @Test
    void worktreeにコミットしていない変更があれば止まる() throws Exception {
        write(ready().resolve("new.txt"), "途中の変更\n");

        assertStopped("コミットしていない変更", "0001-coupon");
    }

    @Test
    void 衝突するならファイル名を示して止まる() throws Exception {
        Path worktree = worktree("feature/0001-coupon", "main");
        write(worktree.resolve("app.txt"), "feature の変更\n");
        commitAll(worktree, "feature の変更");
        request("feature/0001-coupon", "main", "タイトル - 0001", "OK");
        write(root.resolve("app.txt"), "main の変更\n");
        commitAll(root, "main の変更");

        assertStopped("衝突", "app.txt", "main を取り込んで");
    }

    @Test
    void specが衝突しても止まりブランチを切り替えない() throws Exception {
        Path worktree = specReady();
        git(worktree, "switch", "-q", "feature/0001-coupon");
        write(worktree.resolve("spec.md"), "feature 側の spec\n");
        commitAll(worktree, "feature 側の変更");
        git(worktree, "switch", "-q", "feature/0001-coupon-spec");

        assertStopped("衝突", "spec.md", "feature/0001-coupon を取り込んで");
        assertThat(git(worktree, "branch", "--show-current")).isEqualTo("feature/0001-coupon-spec");
    }

    @Test
    void 元のフォルダがmainでなければ止まる() throws Exception {
        ready();
        git(root, "switch", "-q", "-c", "other");

        assertStopped("main ではありません", "git switch main");
    }

    @Test
    void OKの後にコミットが増えていたら止まる() throws Exception {
        Path worktree = ready();
        write(worktree.resolve("later.txt"), "後から足した変更\n");
        commitAll(worktree, "後から足した変更");

        assertStopped("OK した後に", "まとめの作り直し");
    }

    @Test
    void ブランチがなければ止まる() throws Exception {
        request("main", "main", "タイトル - 0001", "OK");
        String text = Files.readString(requestFile("main")).replace("branch: main", "branch: feature/0009-gone");
        write(requestFile("main"), text);

        assertStopped("ブランチがありません", "feature/0009-gone");
    }

    @Test
    void 進め方がPRなら止まる() throws Exception {
        ready();
        git(root, "config", "workflow.mode", "pr");

        assertStopped("GitHub でマージ");
    }

    @Test
    void 進め方が知らない値なら止まる() throws Exception {
        ready();
        git(root, "config", "workflow.mode", "abc");

        assertStopped("workflow.mode", "abc");
    }

    @Test
    void OKでない受け入れ条件があれば注意してからマージできる() throws Exception {
        changeReady("feature/0001-coupon", "main", "タイトル - 0001", "OK", "未確認");

        String output = merge("1\ny\n");

        assertThat(output).containsSubsequence("注意", "1 件", "マージしますか");
        assertThat(root.resolve("feature-0001-coupon.txt")).exists();
    }

    @Test
    void すべてOKなら注意を出さない() throws Exception {
        ready();

        assertThat(merge("1\n\n")).doesNotContain("注意");
    }

    /** Windows では、使用中のファイルがあるとフォルダを消せない。 */
    @Test
    @EnabledOnOs(OS.WINDOWS)
    void フォルダを消しきれなくてもマージは成功とし場所を示す() throws Exception {
        Path worktree = ready();
        Path used = worktree.resolve(".merge-requests/used.txt");
        write(used, "使用中\n");

        String output;
        try (var _ = new FileInputStream(used.toFile())) {
            output = merge("1\ny\n");
        }

        assertThat(exitCode).isZero();
        assertThat(output).contains("main にマージしました", "消しきれなかったフォルダ", "0001-coupon");
        assertThat(root.resolve("feature-0001-coupon.txt")).exists();
        assertThat(git(root, "branch", "--list", "feature/0001-coupon")).isEmpty();
        assertThat(requestFile("feature/0001-coupon")).doesNotExist();
    }

    void assertStopped(String... messages) throws Exception {
        String refs = git(root, "for-each-ref");
        String status = git(root, "status", "--porcelain");
        String worktrees = git(root, "worktree", "list");

        String output = merge("1\ny\n");

        assertThat(output).contains(messages).doesNotContain("にマージしました");
        assertThat(exitCode).isEqualTo(1);
        assertThat(git(root, "for-each-ref")).isEqualTo(refs);
        assertThat(git(root, "status", "--porcelain")).isEqualTo(status);
        assertThat(git(root, "worktree", "list")).isEqualTo(worktrees);
        assertThat(root.resolve(".merge-requests")).isNotEmptyDirectory();
    }

    Path ready() throws Exception {
        return changeReady("feature/0001-coupon", "main", "タイトル - 0001", "OK");
    }

    Path specReady() throws Exception {
        Path worktree = worktree("feature/0001-coupon", "main");
        git(worktree, "switch", "-q", "-c", "feature/0001-coupon-spec");
        write(worktree.resolve("spec.md"), "設計\n");
        commitAll(worktree, "spec を追加");
        request("feature/0001-coupon-spec", "feature/0001-coupon", "spec: 設計を追加 - 0001");
        return worktree;
    }

    /** worktree で変更をコミットし、人の OK が済んだ状態にする。 */
    Path changeReady(String branch, String target, String title, String... results) throws Exception {
        Path worktree = worktree(branch, target);
        write(worktree.resolve(branch.replace('/', '-') + ".txt"), "1行目\n2行目\n");
        commitAll(worktree, title);
        request(branch, target, title, results);
        return worktree;
    }

    Path worktree(String branch, String from) throws Exception {
        Path worktree = root.resolve(".worktrees").resolve(branch.substring(branch.indexOf('/') + 1));
        git(root, "worktree", "add", "-q", worktree.toString(), "--no-track", "-b", branch, from);
        return worktree;
    }

    void request(String branch, String target, String title, String... results) throws Exception {
        List<String> lines = new ArrayList<>(List.of("---", "branch: " + branch, "target: " + target,
                "commit: " + git(root, "rev-parse", branch), "title: \"" + title + "\"", "---", "",
                "## 概要", "", "クーポンの割引を足した。", ""));
        if (results.length > 0) {
            lines.addAll(List.of("## 受け入れ条件の確認", "", "| 条件 | 結果 | 確認方法 |", "|---|---|---|"));
            for (int i = 0; i < results.length; i++) {
                lines.add("| AC%d: 条件%d | %s | テスト |".formatted(i + 1, i + 1, results[i]));
            }
        }
        lines.addAll(List.of("", "---", "", "<details>", "<summary>AI レビュー用の文脈</summary>", "",
                "AI 向けの文脈", "", "</details>", ""));
        write(requestFile(branch), String.join("\n", lines));
    }

    Path requestFile(String branch) {
        return root.resolve(".merge-requests").resolve(branch.replace('/', '-') + ".md");
    }

    String merge(String input) throws Exception {
        return mergeFrom(root, input);
    }

    String mergeFrom(Path dir, String input) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        exitCode = new Merge(dir, new BufferedReader(new StringReader(input)), out).run();
        return bytes.toString(StandardCharsets.UTF_8);
    }

    void commitAll(Path dir, String message) throws Exception {
        git(dir, "add", "-A");
        git(dir, "commit", "-q", "-m", message);
    }

    void write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    String git(Path dir, String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        Process process = new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
        assertThat(process.waitFor()).as("git %s%n%s", String.join(" ", args), output).isZero();
        return output;
    }
}
