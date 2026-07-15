import java.util.Scanner;
import java.io.File;

public class Main {
    private static String findExecutable(String s){
        String path = System.getenv("PATH");
        String[] dirs = path.split(File.pathSeparator);
        for(int i = 0; i < dirs.length; i++){
            File file = new File(dirs[i], s);
            if(file.exists() && file.canExecute()){
                return file.getAbsolutePath();
            }
        }
        return null;
    }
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
                    // String path = System.getenv("PATH");
                    // String[] pathDirs = path.split(File.pathSeparator);
                    // boolean found = false;
                    // for(int i = 0; i < pathDirs.length; i++){
                    //     File file = new File(pathDirs[i],body);
                    //     if(file.exists() && file.canExecute()){
                    //         System.out.println(body + " is " + file.getAbsolutePath());
                    //         found = true;
                    //         break;
                    //     }
                    // }
                    // if(!found){
                    //     System.out.println(body + ": not found");
                    // }
                    String path = findExecutable(body);
                    if(path == null)   System.out.println(body + ": not found");
                    else    System.out.println(body + " is " + path); 
                }
            }
            else if(command.startsWith("echo ")){
                System.out.println(command.substring(5));
            }
            else{
                String[] parts = command.trim().split("\\s+");
                String path = findExecutable(parts[0]);
               if(path == null)   System.out.println(command+": command not found");
               else{
                // parts[0] = path;
                ProcessBuilder pb = new ProcessBuilder(parts);
                pb.inheritIO();

                Process process = pb.start();
                process.waitFor();
               }
            }
                // System.out.println(command+": command not found");
        }
    }
}
