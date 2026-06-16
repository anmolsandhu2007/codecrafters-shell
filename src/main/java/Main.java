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
            else if(command.startsWith("type echo ") | command.startsWith("type exit ") ){
                System.out.println(command.substring(5) + " is a shell builtin");
            }
            else{
                System.out.println(command + ": not found");
            }
           
        }
        
    }
}
