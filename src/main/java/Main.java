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
        boolean escape = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            // If escape is active (ONLY outside quotes)
            if (escape) {
                current.append(c);
                escape = false;
                continue;
            }

            // BACKSLASH (only outside quotes)
            if (!inSingleQuote && !inDoubleQuote && c == '\\') {
                escape = true;
                continue;
            }

            // SINGLE QUOTES (ignored if in double quotes)
            if (c == '\'' && !inDoubleQuote) {
                inSingleQuote = !inSingleQuote;
                continue;
            }

            // DOUBLE QUOTES (ignored if in single quotes)
            if (c == '"' && !inSingleQuote) {
                inDoubleQuote = !inDoubleQuote;
                continue;
            }

            // SPACE handling (only outside quotes)
            if (c == ' ' && !inSingleQuote && !inDoubleQuote) {
                if (current.length() > 0) {
                    args.add(current.toString());
                    current.setLength(0);
                }
            } else {
                current.append(c);
            }
        }

        if (escape) {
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