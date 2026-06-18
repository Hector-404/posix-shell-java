import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        // TODO: Uncomment the code below to pass the first stage
        Scanner sc = new Scanner(System.in);
        while(true){
            System.out.print("$ ");
            String command = sc.nextLine();
            if(command.substring(0,4).equals("echo")){
                System.out.println("\n"+command.substring(5));
            }
            else if(!command.equals("exit"))
                System.out.println(command+": command not found");
            else
                //System.exit(0);
            break;
        }
    }
}
