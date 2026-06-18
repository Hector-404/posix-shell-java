import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        // TODO: Uncomment the code below to pass the first stage
        Scanner sc = new Scanner(System.in);
        while(true){
            System.out.print("$ ");
            String command = sc.nextLine();
            if(command.equals("exit"))
                break;
            else if(command.startsWith("type ")){
                if(command.substring(5).equals("echo")||command.substring(5).equals("exit")||command.substring(5).equals("type"))
                    System.out.println(command.substring(5)+" is a shell builtin");
                else
                    System.out.println(command.substring(5)+": not found");
            }
            else if(command.startsWith("echo ")){
                System.out.println(command.substring(5));
            }
            else
                System.out.println(command+": command not found");
        }
    }
}
