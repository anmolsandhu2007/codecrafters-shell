import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        
        
        Scanner sc = new Scanner(System.in);
        while(true){ 
            System.out.print("$ ");
            String command = sc.nextLine();
            
            if(command.equals("exit")){
                break;
            }
            else if(command.startsWith("echo ")){
                System.out.println(command.substring(5));
            }
            else if(command.startsWith("type echo") ){
                System.out.println("echo is a shell builtin");
            }
            else if(command.startsWith("type exit") ){
                System.out.println("exit is a shell builtin");
            }
            else if(command.startsWith("type type") ){
                System.out.println("type is a shell builtin");
            }
            else if(command.startsWith("type ")){
                System.out.println(command.substring(5) + ": not found");
            }
            else{
                System.out.println(command+ ": not found");
            }
           
        }
        
    }
}
