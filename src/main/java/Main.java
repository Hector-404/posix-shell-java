import java.util.Scanner;
import java.io.File;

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
                String body = command.substring(5);
                if(body.equals("echo")||body.equals("exit")||body.equals("type"))
                    System.out.println(body + " is a shell builtin");
                else{
                    String path = System.getenv("PATH");
                    String[] pathDirs = path.split(File.pathSeparator);
                    boolean found = false;
                    for(int i = 0; i < pathDirs.length; i++){
                        File file = new File(pathDirs[i],body);
                        if(file.exists() && file.canExecute()){
                            System.out.println(body + " is " + file.getAbsolutePath());
                            found = true;
                            break;
                        }
                    }
                    if(!found){
                        System.out.println(body + ": not found");
                    }
                }
            }
            else if(command.startsWith("echo ")){
                System.out.println(command.substring(5));
            }
            else
                System.out.println(command+": command not found");
        }
    }
}
