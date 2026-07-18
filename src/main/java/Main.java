import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.Set;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class Main {

    private static final Set<String> builtins = Set.of(
        "echo",
        "exit",
        "type",
        "pwd",
        "cd"
    );
    private static void runType(String arguments){
        List<String> tokens = tokenize(arguments);
        for(String s : tokens){
            if(builtins.contains(s))
                    System.out.println(s + " is a shell builtin");
            else{
                String path = findExecutable(s);
                if(path == null)   System.out.println(s + ": not found");
                else    System.out.println(s + " is " + path); 
            }
        }
    }

    private static void runExit(){
        System.exit(0);
    }

    private static void runPwd(){
        System.out.println(System.getProperty("user.dir"));     //Prints the current working directory (CWD) of your Java program
    }

    private static void runCd(String path){
        String originalPath = path;
                if(path.startsWith("~")){
                    // !!! IMPORTANT
                    // '~' is expanded using the HOME environment variable, not Java's user.home property.
                    // Real Unix shells use HOME, so use System.getenv("HOME"), not System.getProperty("user.home").

                    // For `cd ~`, use System.getenv("HOME").
                    // CodeCrafters changes the HOME environment variable during tests.
                    // System.getProperty("user.home") may still point to the JVM's original home directory, causing tests to fail.
                    
                    path = System.getenv("HOME") + path.substring(1);
                }
                /* 
                File dir = new File(path);
                if(dir.exists() && dir.isDirectory() && dir.isAbsolute()){
                    System.setProperty("user.dir", dir.getAbsolutePath());
                }
                else    System.out.println("cd: " + path + ": No such file or directory");
                */

                Path current  = Paths.get(System.getProperty("user.dir"));
                Path target = current.resolve(path).normalize();
                if(Files.exists(target) && Files.isDirectory(target)){
                    System.setProperty("user.dir", target.toString());
                }
                else    System.out.println("cd: " + originalPath + ": No such file or directory");
    }

    private static void runEcho(String body){
        List<String> tokens = tokenize(body);
        if(tokens.contains(">")){
            File file = null;
            while(tokens.contains(">")){
                int index = tokens.indexOf(">");
                if (index + 1 >= tokens.size()) {
                System.err.println("syntax error: expected filename after '>'");
                return;
                }
                String location = tokens.get(index + 1);
                file = new File(location);
                // try {
                //     new PrintWriter(file).close();
                // } catch (FileNotFoundException e) {
                //     System.err.println(e.getMessage());
                //     return;
                // }
                tokens.remove(index + 1);
                tokens.remove(index);
            }
            try (PrintWriter out = new PrintWriter(file)) {
                for (int i = 0; i < tokens.size(); i++) {
                    if (i > 0) out.print(" ");
                    out.print(tokens.get(i));
                }
                out.println();
            }
            catch (FileNotFoundException e) {
                System.err.println(e.getMessage());
            }
        }
        else{
            for(int i = 0; i < tokens.size(); i++){
                if(i > 0)   System.out.print(" ");
                System.out.print(tokens.get(i));
                }
            System.out.println();
        }
    }

    private static List<String> tokenize(String body){
        boolean SQ = false;   //Single Quote Marker
        boolean DQ = false;   //Double Quote Marker
        char[] ch = body.toCharArray();
        boolean tokenStarted = false;
        boolean backSlash = false;
        List<String> tokens = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        for(int i = 0; i < ch.length; i++){
            char c = ch[i];
            if(SQ == false && DQ == false){
                if(c == '\\' && backSlash == false){
                    backSlash = true;
                    continue;
                }
                else if(backSlash){
                    sb.append(c);
                    backSlash = false;
                    continue;
                }
                else if(c == '>' || (c == '1' && i+1 < ch.length && ch[i+1] == '>')){
                    if(c == '1'){
                        i++;
                        c = '>';
                    }
                    if(tokenStarted){
                        tokens.add(sb.toString());
                        sb.setLength(0);
                    }
                    tokens.add(">");
                    tokenStarted = false;
                    continue;
                }
                else if(c == ' '){
                    if(tokenStarted){
                        tokens.add(sb.toString());
                        tokenStarted = false;
                        sb.setLength(0);
                    }
                    continue;
                }
                else if(c == '\''){
                    SQ = true;
                    tokenStarted = true;
                    continue;
                }
                else if(c =='"'){
                    DQ = true;
                    tokenStarted = true;
                    continue;
                }
                else{
                    sb.append(c);
                    tokenStarted = true;
                    continue;
                }
            }
            else if(SQ == true && DQ == false){
                if(c == '\''){
                    SQ = false;
                    continue;
                }
                else{
                    sb.append(c);
                    tokenStarted = true;
                    continue;
                }
            }
            else if(DQ == true && SQ == false){
                if(c == '\\' && backSlash == false){
                    backSlash = true;
                    continue;
                }
                else if(backSlash){
                    if(c == '\\' || c == '"'){
                        backSlash = false;
                        sb.append(c);
                        continue;
                    }
                }
                else if(c == '"'){
                    DQ = false;
                    continue;
                }
                else{
                    sb.append(c);
                    tokenStarted = true;
                    continue;
                }
            }
        }
        if(tokenStarted){
            tokens.add(sb.toString());
        }
        return tokens;
    }

    private static String findExecutable(String s){     //return Absolute Path
        String path = System.getenv("PATH");    //get PATH
        if (path == null)    return null;

        String[] dirs = path.split(File.pathSeparator);     //Split PATH into directories
        for(int i = 0; i < dirs.length; i++){
            File file = new File(dirs[i], s);      //Add the file we are looking for to the end of each directory to check if it exits and if it can execute
            if(file.exists() && file.canExecute()){
                return file.getAbsolutePath();
            }
        }

        return null;
    }
    public static void main(String[] args) throws Exception {
        Scanner sc = new Scanner(System.in);
        outer:
        while(true){
            System.out.print("$ ");
            String command = sc.nextLine();
            if(command.equals("exit")){
                sc.close();
                runExit();
            }
            else if(command.startsWith("type "))
                runType(command.substring(5));
            else if(command.startsWith("echo ")){
                runEcho(command.substring(5));
                /* 
                boolean SQ = false;   //Single Quote Marker
                char[] ch = body.toCharArray();
                List<String> tokens = new ArrayList<>();
                StringBuilder sb = new StringBuilder();
                for(char c : ch){
                    if(c == '\'' && SQ == false){
                        SQ = true;
                        continue;
                    }
                    else if(c == '\'' && SQ == true){
                        SQ = false;
                        continue;
                    }
                    else if(c == ' ' && SQ == false){
                        if(sb.length() == 0)    continue;
                        tokens.add(sb.toString());
                        sb.setLength(0);
                        continue;
                    }
                    else{
                        sb.append(c);
                    }
                }
                */
            }
            else if(command.equals("pwd"))
                runPwd();
            else if(command.startsWith("cd "))
                runCd(command.substring(3));
            else{
                // String[] parts = command.trim().split("\\s+");
                List<String> parts = tokenize(command);
                String path = findExecutable(parts.getFirst());
               if(path == null)   System.out.println(command+": command not found");
               else{
                    // parts.set(0, path);

                    File file = null;
                    if(parts.contains(">")){
                        while(parts.contains(">")){
                            int index = parts.indexOf(">");
                            if(index + 1 >= parts.size()){
                                System.err.println("syntax error: expected filename after '>'");
                                continue outer;
                            }
                            String location = parts.get(index + 1);
                            file = new File(location);
                            parts.remove(index + 1);
                            parts.remove(index);
                        }
                    }

                    ProcessBuilder pb = new ProcessBuilder(parts);  //Prepares information needed to launch another program
                    if(file != null){
                        pb.redirectOutput(file);
                        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                    }
                    else{
                        pb.inheritIO();
                    }

                    Process process = pb.start();   //Java starts the executable and gives you a Process object
                    process.waitFor();
               }
            }
        }
    }
}