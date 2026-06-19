import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

public class Main {

    private static boolean isBuiltin(String cmd) {
        return cmd.equals("echo")
                || cmd.equals("exit")
                || cmd.equals("type")
                || cmd.equals("pwd")
                || cmd.equals("cd");
    }

    // 🔥 NEW: tokenizer with single quote support
   private static List<String> tokenize(String input) {
        List<String> args = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        boolean inSingleQuote = false;
        boolean inDoubleQuote = false;
        boolean escapeOutside = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            // =========================
            // OUTSIDE QUOTES ESCAPE
            // =========================
            if (!inSingleQuote && !inDoubleQuote) {
                if (escapeOutside) {
                    current.append(c);
                    escapeOutside = false;
                    continue;
                }

                if (c == '\\') {
                    escapeOutside = true;
                    continue;
                }

                if (c == '\'') {
                    inSingleQuote = true;
                    continue;
                }

                if (c == '"') {
                    inDoubleQuote = true;
                    continue;
                }

                if (c == ' ') {
                    if (current.length() > 0) {
                        args.add(current.toString());
                        current.setLength(0);
                    }
                    continue;
                }

                current.append(c);
                continue;
            }

            // =========================
            // SINGLE QUOTES (literal)
            // =========================
            if (inSingleQuote) {
                if (c == '\'') {
                    inSingleQuote = false;
                } else {
                    current.append(c);
                }
                continue;
            }

            // =========================
            // DOUBLE QUOTES (NEW LOGIC)
            // =========================
            if (inDoubleQuote) {

                if (c == '"') {
                    inDoubleQuote = false;
                    continue;
                }

                if (c == '\\') {
                    // lookahead
                    if (i + 1 < input.length()) {
                        char next = input.charAt(i + 1);

                        if (next == '"' || next == '\\') {
                            current.append(next);
                            i++; // skip next char
                            continue;
                        } else {
                            // backslash treated literally in this stage
                            current.append('\\');
                            continue;
                        }
                    } else {
                        current.append('\\');
                        continue;
                    }
                }

                current.append(c);
            }
        }

        if (escapeOutside) {
            current.append('\\');
        }

        if (current.length() > 0) {
            args.add(current.toString());
        }

        return args;
    }

    public static void main(String[] args) throws Exception {

        Scanner sc = new Scanner(System.in);

        String currentDirectory = System.getProperty("user.dir");

        while (true) {

            System.out.print("$ ");
            String command = sc.nextLine();

            if (command.equals("exit") || command.equals("exit 0")) {
                break;
            }

            else if (command.startsWith("echo")) {

                List<String> partsList = tokenize(command);

                // remove "echo" itself
                partsList.remove(0);

                System.out.println(String.join(" ", partsList));
            }

            else if (command.equals("pwd")) {
                System.out.println(currentDirectory);
            }

            else if (command.startsWith("cd ")) {

                String targetDir = command.substring(3).trim();

                if (targetDir.equals("~")) {
                    currentDirectory = System.getenv("HOME");
                    continue;
                }

                Path newPath;

                if (Paths.get(targetDir).isAbsolute()) {
                    newPath = Paths.get(targetDir);
                } else {
                    newPath = Paths.get(currentDirectory, targetDir);
                }

                newPath = newPath.normalize();

                if (Files.exists(newPath) && Files.isDirectory(newPath)) {
                    currentDirectory = newPath.toAbsolutePath().toString();
                } else {
                    System.out.println(
                            "cd: " + targetDir + ": No such file or directory");
                }
            }

            else if (command.startsWith("type ")) {

                String cmd = command.substring(5);

                if (isBuiltin(cmd)) {
                    System.out.println(cmd + " is a shell builtin");
                } else {

                    String pathEnv = System.getenv("PATH");
                    String[] dirs = pathEnv.split(File.pathSeparator);

                    boolean found = false;

                    for (String dir : dirs) {

                        Path p = Paths.get(dir, cmd);

                        if (Files.exists(p) && Files.isExecutable(p)) {
                            System.out.println(cmd + " is " + p);
                            found = true;
                            break;
                        }
                    }

                    if (!found) {
                        System.out.println(cmd + ": not found");
                    }
                }
            }

            else {

                // 🔥 NEW: proper shell-style parsing
                List<String> partsList = tokenize(command);
                if (partsList.isEmpty()) continue;

                String[] parts = partsList.toArray(new String[0]);
                String cmd = parts[0];

                String pathEnv = System.getenv("PATH");
                String[] dirs = pathEnv.split(File.pathSeparator);

                boolean found = false;

                for (String dir : dirs) {

                    Path p = Paths.get(dir, cmd);

                    if (Files.exists(p) && Files.isExecutable(p)) {

                        found = true;

                        ProcessBuilder pb = new ProcessBuilder(parts);
                        pb.directory(new File(currentDirectory));
                        pb.inheritIO();

                        Process process = pb.start();
                        process.waitFor();

                        break;
                    }
                }

                if (!found) {
                    System.out.println(cmd + ": not found");
                }
            }
        }

        sc.close();
    }
}