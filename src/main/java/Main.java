import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {

        Scanner sc = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");
            String command = sc.nextLine();

            if (command.equals("exit")) {
                break;
            }

            else if (command.startsWith("echo ")) {
                System.out.println(command.substring(5));
            }
            else if(command.equals("pwd")) {
                System.out.println(System.getProperty("user.dir"));
            }
            else if (command.startsWith("type ")) {

                String cmd = command.substring(5);

                if (cmd.equals("echo")
                    || cmd.equals("exit")
                    || cmd.equals("type")
                    || cmd.equals("pwd")) {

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