import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Scanner;

public class Main {

    private static boolean isBuiltin(String cmd) {
        return cmd.equals("echo")
                || cmd.equals("exit")
                || cmd.equals("type")
                || cmd.equals("pwd")
                || cmd.equals("cd");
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

            else if (command.startsWith("echo ")) {
                System.out.println(command.substring(5));
            }

            else if (command.equals("pwd")) {
                System.out.println(currentDirectory);
            }

            else if (command.startsWith("cd ")) {

                String targetDir = command.substring(3);

                // Handle cd ~
                if (targetDir.equals("~")) {
                    currentDirectory = System.getenv("HOME");
                    
                }

                Path newPath;

                // Absolute path
                if (Paths.get(targetDir).isAbsolute()) {
                    newPath = Paths.get(targetDir);
                }
                // Relative path
                else {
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

                String[] parts = command.split(" ");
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