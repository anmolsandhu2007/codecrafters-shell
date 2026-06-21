import java.io.File;
import java.nio.file.*;
import java.util.*;

public class Main {
    
    // =========================
    // JOB STRUCTURE
    // =========================
    static class Job {

        int id;
        Process process;
        String command;
        String status;

        Job(int id, Process process, String command, String status) {

            this.id = id;
            this.process = process;
            this.command = command;
            this.status = status;
        }
    }
    

       
 private static void executePipeline(String command, String currentDirectory) throws Exception {
    String[] pipelineParts = command.split("\\|");
    
    // 1. Check if there is any shell builtin anywhere in the pipeline chain
    boolean hasBuiltin = false;
    for (String part : pipelineParts) {
        List<String> args = tokenize(part.trim());
        if (!args.isEmpty() && isBuiltin(args.get(0))) {
            hasBuiltin = true;
            break;
        }
    }

    // =========================================================================
    // PATH A: Pure External Pipeline (Optimized Native Execution)
    // =========================================================================
    if (!hasBuiltin) {
        List<ProcessBuilder> builders = new ArrayList<>();
        
        for (String part : pipelineParts) {
            List<String> args = tokenize(part.trim());
            if (args.isEmpty()) continue;
            
            ProcessBuilder pb = new ProcessBuilder(args);
            pb.directory(new File(currentDirectory));
            
            // Standard error inherits directly to the terminal
            pb.redirectError(ProcessBuilder.Redirect.INHERIT);
            builders.add(pb);
        }

        if (builders.isEmpty()) return;

        // Set the final stage's output to go back to the terminal
        builders.get(builders.size() - 1).redirectOutput(ProcessBuilder.Redirect.INHERIT);

        // Dispatches all processes concurrently; OS connects the pipes
        List<Process> processes = ProcessBuilder.startPipeline(builders);
        
        // Wait for the final command in the chain to complete
        processes.get(processes.size() - 1).waitFor();
        return;
    }

    // =========================================================================
    // PATH B: Hybrid Pipeline (Handles both Builtins & External Programs)
    // =========================================================================
    java.io.InputStream inputSource = System.in;
    
    for (int i = 0; i < pipelineParts.length; i++) {
        String part = pipelineParts[i].trim();
        List<String> args = tokenize(part);
        if (args.isEmpty()) continue;
        
        boolean isLast = (i == pipelineParts.length - 1);
        String cmdName = args.get(0);
        
        if (isBuiltin(cmdName)) {
            // Stage is a shell Built-in
            String builtinResult = executeBuiltin(part);
            
            // Asynchronously drain previous pipeline output if a builtin intercepts it mid-chain
            if (inputSource != System.in && inputSource != null) {
                final java.io.InputStream fIn = inputSource;
                Thread drainer = new Thread(() -> {
                    try {
                        byte[] buffer = new byte[1024];
                        while (fIn.read(buffer) != -1);
                        fIn.close();
                    } catch (Exception ignored) {}
                });
                drainer.start();
            }
            
            // Forward this builtin's data stream down the pipeline
            if (isLast) {
                System.out.print(builtinResult);
                inputSource = System.in;
            } else {
                inputSource = new java.io.ByteArrayInputStream(builtinResult.getBytes());
            }
            
        } else {
            // Stage is an External Binary
            ProcessBuilder pb = new ProcessBuilder(args);
            pb.directory(new File(currentDirectory));
            pb.redirectError(ProcessBuilder.Redirect.INHERIT);
            
            // Set up input configuration for this pipeline stage
            if (inputSource == System.in) {
                pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
            } else {
                pb.redirectInput(ProcessBuilder.Redirect.PIPE);
            }
            
            // Set up output configuration for this pipeline stage
            if (isLast) {
                pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
            } else {
                pb.redirectOutput(ProcessBuilder.Redirect.PIPE);
            }
            
            Process p = pb.start();
            
            // If there's data from a preceding stage, pipe it to this new process in a separate thread
            if (inputSource != System.in && inputSource != null) {
                final java.io.InputStream src = inputSource;
                final java.io.OutputStream dest = p.getOutputStream();
                Thread pipeThread = new Thread(() -> {
                    try {
                        byte[] buffer = new byte[1024];
                        int len;
                        while ((len = src.read(buffer)) != -1) {
                            dest.write(buffer, 0, len);
                        }
                        dest.flush();
                    } catch (Exception ignored) {
                    } finally {
                        try { dest.close(); } catch (Exception ignored) {}
                        try { src.close(); } catch (Exception ignored) {}
                    }
                });
                pipeThread.start();
            }
            
            if (isLast) {
                p.waitFor();
                inputSource = System.in;
            } else {
                inputSource = p.getInputStream();
            }
        }
    }
} 

private static String executeBuiltin(
        String command
) {

    List<String> parts =
            tokenize(command);

    if (parts.isEmpty()) {

        return "";
    }

    String cmd =
            parts.get(0);

    if (cmd.equals("echo")) {

        return String.join(
                " ",
                parts.subList(
                        1,
                        parts.size()
                )
        ) + "\n";
    }

    if (cmd.equals("type")) {

        if (parts.size() < 2) {

            return "";
        }

        String target =
                parts.get(1);

        if (isBuiltin(target)) {

            return target
                    + " is a shell builtin\n";
        }

        Path exe =
                findExecutable(
                        target
                );

        if (exe != null) {

            return target
                    + " is "
                    + exe
                    + "\n";
        }

        return target
                + ": not found\n";
    }

    return "";
}
       


   
    private static void reapFinishedJobs() {

    List<Job> jobsToRemove = new ArrayList<>();

    for (int i = 0; i < jobsList.size(); i++) {

        Job job = jobsList.get(i);

        if (!job.process.isAlive()) {

            String marker;

            if (i == jobsList.size() - 1) {

                marker = "+";

            } else if (i == jobsList.size() - 2) {

                marker = "-";

            } else {

                marker = " ";
            }

            String cmd = job.command;

            if (cmd.endsWith(" &")) {

                cmd = cmd.substring(
                    0,
                    cmd.length() - 2
                );
            }

            System.out.printf(
                "[%d]%s  %-23s %s%n",
                job.id,
                marker,
                "Done",
                cmd
            );

            jobsToRemove.add(job);
        }
    }

    jobsList.removeAll(jobsToRemove);
}      
    private static int getNextJobNumber() {

        if (jobsList.isEmpty()) {

            return 1;
        }

        int highest = 0;

        for (Job job : jobsList) {

            highest = Math.max(
                highest,
                job.id
            );
        }

        return highest + 1;
    }

    static List<Job> jobsList = new ArrayList<>();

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

            if (Files.exists(p) && Files.isRegularFile(p) && Files.isExecutable(p)) {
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
                if (c == '\'') inSingleQuote = false;
                else current.append(c);
                continue;
            }

            if (inDoubleQuote) {
                if (c == '"') {
                    inDoubleQuote = false;
                    continue;
                }

                if (c == '\\' && i + 1 < input.length()) {
                    char next = input.charAt(i + 1);
                    if (next == '"' || next == '\\') {
                        current.append(next);
                        i++;
                        continue;
                    }
                }

                current.append(c);
            }
        }

        if (escapeOutside) current.append('\\');
        if (current.length() > 0) args.add(current.toString());

        return args;
    }

    public static void main(String[] args) throws Exception {

        Scanner sc = new Scanner(System.in);
        String currentDirectory = System.getProperty("user.dir");

       

        while (true) {

            

            reapFinishedJobs();

            System.out.print("$ ");

            if (!sc.hasNextLine()) break;

            String command = sc.nextLine();

            if (command.equals("exit") || command.equals("exit 0")) {
                break;
            }
            // =========================
            // PIPELINE
            // =========================
            else if (command.contains("|")) {

                executePipeline(
                    command,
                    currentDirectory
                );
            }
            // =========================
            // ECHO
            // =========================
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
                        stdoutFile = partsList.get(++i);
                        appendStdout = false;

                    } else if (token.equals(">>") || token.equals("1>>")) {
                        stdoutFile = partsList.get(++i);
                        appendStdout = true;

                    } else if (token.equals("2>")) {
                        stderrFile = partsList.get(++i);
                        appendStderr = false;

                    } else if (token.equals("2>>")) {
                        stderrFile = partsList.get(++i);
                        appendStderr = true;

                    } else {
                        echoArgs.add(token);
                    }
                }

                String output = String.join(" ", echoArgs);

                // ---------- stderr redirection ----------
                if (stderrFile != null) {

                    Path errPath = Paths.get(stderrFile);

                    if (!errPath.isAbsolute()) {
                        errPath = Paths.get(currentDirectory, stderrFile);
                    }

                    if (appendStderr) {

                        Files.writeString(
                            errPath,
                            "",
                            StandardOpenOption.CREATE,
                            StandardOpenOption.APPEND
                        );

                    } else {

                        Files.writeString(
                            errPath,
                            ""
                        );
                    }
                }

                // ---------- stdout redirection ----------
                if (stdoutFile != null) {

                    Path outPath = Paths.get(stdoutFile);

                    if (!outPath.isAbsolute()) {
                        outPath = Paths.get(currentDirectory, stdoutFile);
                    }

                    if (appendStdout) {

                        Files.writeString(
                            outPath,
                            output + "\n",
                            StandardOpenOption.CREATE,
                            StandardOpenOption.APPEND
                        );

                    } else {

                        Files.writeString(
                            outPath,
                            output + "\n"
                        );
                    }

                } else {

                    System.out.println(output);
                }
            }

            // =========================
            // PWD
            // =========================
            else if (command.equals("pwd")) {
                System.out.println(currentDirectory);
            }

            // =========================
            // CD
            // =========================
            else if (command.startsWith("cd ")) {

                String targetDir = command.substring(3).trim();

                // Handle ~
                if (targetDir.equals("~")) {
                    targetDir = System.getenv("HOME");

                    // Fallback
                    if (targetDir == null) {
                        targetDir = System.getProperty("user.home");
                    }
                }

    Path newPath = Paths.get(targetDir);

    if (!newPath.isAbsolute()) {
        newPath = Paths.get(currentDirectory, targetDir);
    }

    newPath = newPath.normalize();

    if (Files.exists(newPath) && Files.isDirectory(newPath)) {

        currentDirectory = newPath.toString();

    } else {

        System.out.println(
            "cd: " + command.substring(3).trim()
            + ": No such file or directory"
        );
    }
}

            // =========================
            // TYPE
            // =========================
            else if (command.startsWith("type ")) {

                String cmd = command.substring(5);

                if (isBuiltin(cmd)) {
                    System.out.println(cmd + " is a shell builtin");
                } else {
                    Path exe = findExecutable(cmd);
                    if (exe != null) {
                        System.out.println(cmd + " is " + exe);
                    } else {
                        System.out.println(cmd + ": not found");
                    }
                }
            }

            // =========================
            // JOBS
            // =========================
        
            else if (command.equals("jobs")) {

                List<Job> jobsToRemove = new ArrayList<>();

                // First pass: detect completed jobs
                for (Job job : jobsList) {

                    if (!job.process.isAlive()) {

                        job.status = "Done";
                    }
                }

                // Second pass: print jobs
                for (int i = 0; i < jobsList.size(); i++) {

                    Job job = jobsList.get(i);

                    String marker;

                    if (i == jobsList.size() - 1) {

                        marker = "+";

                    } else if (i == jobsList.size() - 2) {

                        marker = "-";

                    } else {

                        marker = " ";
                    }

                    String cmd = job.command;

                    // Running jobs keep &
                    if (job.status.equals("Running")) {

                        System.out.printf(
                            "[%d]%s  %-23s %s%n",
                            job.id,
                            marker,
                            job.status,
                            cmd
                        );

                    }

                    // Done jobs lose &
                    else {

                        if (cmd.endsWith(" &")) {

                            cmd = cmd.substring(
                                0,
                                cmd.length() - 2
                            );
                        }

                        System.out.printf(
                            "[%d]%s  %-23s %s%n",
                            job.id,
                            marker,
                            job.status,
                            cmd
                        );

                        jobsToRemove.add(job);
                    }
                }

                // Third pass: remove completed jobs
                jobsList.removeAll(jobsToRemove);
            }
            
            // =========================
            // EXTERNAL COMMANDS
            // =========================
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
                        stdoutFile = partsList.get(++i);
                        appendStdout = false;

                    } else if (token.equals(">>") || token.equals("1>>")) {
                        stdoutFile = partsList.get(++i);
                        appendStdout = true;

                    } else if (token.equals("2>")) {
                        stderrFile = partsList.get(++i);
                        appendStderr = false;

                    } else if (token.equals("2>>")) {
                        stderrFile = partsList.get(++i);
                        appendStderr = true;

                    } else {
                        cmdParts.add(token);
                    }
                }

                // ✅ CRITICAL FIX
                if (cmdParts.isEmpty()) {
                    System.out.println(command + ": command not found");
                    continue;
                }

                String[] parts = cmdParts.toArray(new String[0]);
                String cmd = parts[0];

                Path executable = findExecutable(cmd);

                if (executable == null) {
                    System.out.println(cmd + ": command not found");
                    continue;
                }

                ProcessBuilder pb = new ProcessBuilder(parts);
                pb.directory(new File(currentDirectory));

                // stdout
                if (stdoutFile != null) {

                    Path outPath = Paths.get(stdoutFile);
                    if (!outPath.isAbsolute()) {
                        outPath = Paths.get(currentDirectory, stdoutFile);
                    }

                    File outFile = outPath.toFile();

                    if (appendStdout) {
                        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(outFile));
                    } else {
                        pb.redirectOutput(outFile);
                    }

                } else {
                    pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                }

                // stderr
                if (stderrFile != null) {

                    Path errPath = Paths.get(stderrFile);
                    if (!errPath.isAbsolute()) {
                        errPath = Paths.get(currentDirectory, stderrFile);
                    }

                    File errFile = errPath.toFile();

                    if (appendStderr) {
                        pb.redirectError(ProcessBuilder.Redirect.appendTo(errFile));
                    } else {
                        pb.redirectError(errFile);
                    }

                } else {
                    pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                }

                Process process = pb.start();

                if (runInBackground) {

                    int jobId = getNextJobNumber();

                    jobsList.add(
                        new Job(
                            jobId,
                            process,
                            command,
                            "Running"
                        )
                    );

                    System.out.println(
                        "[" + jobId + "] "
                        + process.pid()
                    );

                } else {

                    process.waitFor();
                }
            }
        }

        sc.close();
    }
}