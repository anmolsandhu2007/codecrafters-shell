import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.nio.file.StandardOpenOption;

public class Main {

    private static boolean isBuiltin(String cmd) {
    return cmd.equals("echo")
            || cmd.equals("exit")
            || cmd.equals("type")
            || cmd.equals("pwd")
            || cmd.equals("cd")
            || cmd.equals("jobs");   
}

    private static Path findExecutable(String cmd) {

        String pathEnv = System.getenv("PATH");
        String[] dirs = pathEnv.split(File.pathSeparator);

        for (String dir : dirs) {

            Path p = Paths.get(dir, cmd);

            if (Files.exists(p)
                    && Files.isRegularFile(p)
                    && Files.isExecutable(p)) {
                return p;
            }
        }

        return null;
    }

    private static List<String> tokenize(String input) {
        List<String> args = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        boolean inSingleQuote = false;
        boolean inDoubleQuote = false;
        boolean escapeOutside = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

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

            if (inSingleQuote) {
                if (c == '\'') {
                    inSingleQuote = false;
                } else {
                    current.append(c);
                }
                continue;
            }

            if (inDoubleQuote) {

                if (c == '"') {
                    inDoubleQuote = false;
                    continue;
                }

                if (c == '\\') {
                    if (i + 1 < input.length()) {
                        char next = input.charAt(i + 1);

                        if (next == '"' || next == '\\') {
                            current.append(next);
                            i++;
                            continue;
                        } else {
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
        int jobCounter = 1;
        while (true) {

            System.out.print("$ ");

            if (!sc.hasNextLine()) break;

            String command = sc.nextLine();

            if (command.equals("exit") || command.equals("exit 0")) {
                break;
            }

            
            else if (command.startsWith("echo")) {

                List<String> partsList = tokenize(command);

                String stdoutFile = null;
                String stderrFile = null;

                boolean appendStdout = false;
                boolean appendStderr = false;

                List<String> echoArgs = new ArrayList<>();

                for (int i = 1; i < partsList.size(); i++) {

                    String token = partsList.get(i);

                    if (token.equals(">") || token.equals("1>")) {

                        stdoutFile = partsList.get(i + 1);
                        appendStdout = false;
                        i++;

                    } else if (token.equals(">>") || token.equals("1>>")) {

                        stdoutFile = partsList.get(i + 1);
                        appendStdout = true;
                        i++;

                    } else if (token.equals("2>")) {

                        stderrFile = partsList.get(i + 1);
                        appendStderr = false;
                        i++;

                    } else if (token.equals("2>>")) {

                        stderrFile = partsList.get(i + 1);
                        appendStderr = true;
                        i++;

                    } else if (token.equals("2>") || token.equals("2>>")) {
                        i++; // safety skip
                    } else {
                        echoArgs.add(token);
                    }
                }

                String output = String.join(" ", echoArgs);

                
                if (stdoutFile != null) {

                    Path outPath = Paths.get(stdoutFile);

                    if (!outPath.isAbsolute()) {
                        outPath = Paths.get(currentDirectory, stdoutFile);
                    }

                    if (appendStdout) {
                        Files.writeString(outPath,
                                output + System.lineSeparator(),
                                StandardOpenOption.CREATE,
                                StandardOpenOption.APPEND);
                    } else {
                        Files.writeString(outPath,
                                output + System.lineSeparator());
                    }

                } else {
                    System.out.println(output);
                }

                // STDERR (echo normally has none, but we support redirection correctness)
                if (stderrFile != null) {

                    Path errPath = Paths.get(stderrFile);

                    if (!errPath.isAbsolute()) {
                        errPath = Paths.get(currentDirectory, stderrFile);
                    }

                    if (appendStderr) {
                        Files.writeString(errPath, "",
                                StandardOpenOption.CREATE,
                                StandardOpenOption.APPEND);
                    } else {
                        Files.writeString(errPath, "");
                    }
                }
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
                    System.out.println("cd: " + targetDir + ": No such file or directory");
                }
            }

            else if (command.startsWith("type ")) {
                String cmd = command.substring(5);

                if (isBuiltin(cmd)) {
                    System.out.println(cmd + " is a shell builtin");
                } else {

                    Path executable = findExecutable(cmd);

                    if (executable != null) {
                        System.out.println(cmd + " is " + executable);
                    } else {
                        System.out.println(cmd + ": not found");
                    }
                }
            }else if (command.equals("jobs")) {

            }

            
            else {
                
                List<String> partsList = tokenize(command);
                if (partsList.isEmpty()) continue;
                boolean runInBackground = false;

                if (partsList.get(partsList.size() - 1).equals("&")) {
                    runInBackground = true;
                    partsList.remove(partsList.size() - 1);
                }
                List<String> cmdParts = new ArrayList<>();

                String stdoutFile = null;
                String stderrFile = null;

                boolean appendStdout = false;
                boolean appendStderr = false;

                for (int i = 0; i < partsList.size(); i++) {

                    String token = partsList.get(i);

                    if (token.equals(">") || token.equals("1>")) {

                        stdoutFile = partsList.get(i + 1);
                        appendStdout = false;
                        i++;

                    } else if (token.equals(">>") || token.equals("1>>")) {

                        stdoutFile = partsList.get(i + 1);
                        appendStdout = true;
                        i++;

                    } else if (token.equals("2>")) {

                        stderrFile = partsList.get(i + 1);
                        appendStderr = false;
                        i++;

                    } else if (token.equals("2>>")) {

                        stderrFile = partsList.get(i + 1);
                        appendStderr = true;
                        i++;

                    } else {
                        cmdParts.add(token);
                    }
                }
                
                String[] parts = cmdParts.toArray(new String[0]);
                String cmd = parts[0];

                Path executable = findExecutable(cmd);

                

                if (executable != null) {

                    ProcessBuilder pb = new ProcessBuilder(parts);
                    pb.directory(new File(currentDirectory));

                    if (stdoutFile != null) {

                        Path outPath = Paths.get(stdoutFile);
                        if (!outPath.isAbsolute()) {
                            outPath = Paths.get(currentDirectory, stdoutFile);
                        }

                        if (appendStdout) {
                            pb.redirectOutput(ProcessBuilder.Redirect.appendTo(outPath.toFile()));
                        } else {
                            pb.redirectOutput(outPath.toFile());
                        }

                    } else {
                        pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    }

                    if (stderrFile != null) {

                        Path errPath = Paths.get(stderrFile);
                        if (!errPath.isAbsolute()) {
                            errPath = Paths.get(currentDirectory, stderrFile);
                        }

                        if (appendStderr) {
                            pb.redirectError(ProcessBuilder.Redirect.appendTo(errPath.toFile()));
                        } else {
                            pb.redirectError(errPath.toFile());
                        }

                    } else {
                        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                    }

                    Process process = pb.start();

                if (runInBackground) {

                    System.out.println("[" + jobCounter + "] " + process.pid());
                    jobCounter++;

                } else {
                    process.waitFor();
                }

                } else {

                    System.out.println(cmd + ": command not found");
                }
            }
        }
      sc.close();
    }
}