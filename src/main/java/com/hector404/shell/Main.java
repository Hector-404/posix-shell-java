package com.hector404.shell;
//JLine
import org.jline.keymap.KeyMap;
import org.jline.reader.Candidate;
import org.jline.reader.Completer;
import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.ParsedLine;
import org.jline.reader.UserInterruptException;
import org.jline.reader.impl.DefaultParser;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;

import java.util.Collections;
import java.util.HashMap;

import org.jline.reader.Reference;
import org.jline.terminal.Terminal;
import org.jline.utils.InfoCmp;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
// import java.util.Scanner;
import java.util.Set;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.PrintStream;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class Main {

    private static String command;
    public static final Set<String> builtins = Set.of(
        "echo",
        "exit",
        "type",
        "pwd",
        "cd",
        "complete",
        "jobs",
        "history",
        "declare"
    );

    private static final List<String> history = new ArrayList<>();

    private static final Map<Integer,Job> backgroundJobs = new HashMap<>();
    // private static final List<Integer> doneKeys = new ArrayList<>();

    private static void runInBackground(List<String> commandArgs){
        try{
            String commandString = String.join(" ", commandArgs) + " &";
            ProcessBuilder pb = new ProcessBuilder(commandArgs);
            pb.inheritIO();
            Process process = pb.start();
            int newJobNo = nextJobNumber();
            Job job = new Job(newJobNo, process, commandString, "Running");
            backgroundJobs.put(newJobNo, job);
            System.out.println("[" + newJobNo + "] " + process.pid());
        }
        catch(IOException e){
            System.err.println(commandArgs.get(0) + ": command not found");
        }
    }

    public static Map<String,String> programmableCompletionTrackerMap = new HashMap<>();

    private static int lastAppendIndex = 0;

    private static final Map<String,String> shellVar = new HashMap<>();

    private static Terminal terminal;

    // class-level fields, next to terminal/reader
    private static String lastTabWord = null;
    private static int lastTabCursor = -1;

    private static void ringBell(LineReader reader) {
        Terminal terminal = reader.getTerminal();
        terminal.writer().write(7);
        terminal.writer().flush();
    }

    private static RedirectInfo parseRedirects(List<String> tokens){
        RedirectInfo info = new RedirectInfo();
        info.args = new ArrayList<>(tokens);
        if(info.args.contains(">")){
            int index = info.args.indexOf(">");
            while(info.args.contains(">")){
                index = info.args.indexOf(">");
                if(index + 1 >= info.args.size()){
                    throw new IllegalArgumentException("syntax error: expected filename after '>'");
                }
                info.stdoutFile = new File(info.args.get(index + 1));
                info.args.remove(index + 1);
                info.args.remove(index);
            }
        }
        if(info.args.contains("2>")){
            int index = info.args.indexOf("2>");
            while(info.args.contains("2>")){
                index = info.args.indexOf("2>");
                if(index + 1 >= info.args.size()){
                    throw new IllegalArgumentException("syntax error: expected filename after '2>'");
                }
                info.stderrFile = new File(info.args.get(index + 1));
                info.args.remove(index + 1);
                info.args.remove(index);
            }
        }
        if(info.args.contains(">>")){
            info.stdoutAppend = true;
            int index = info.args.indexOf(">>");
            while(info.args.contains(">>")){
                index = info.args.indexOf(">>");
                if(index + 1 >= info.args.size()){
                    throw new IllegalArgumentException("syntax error: expected filename after '>>'");
                }
                info.stdoutFile = new File(info.args.get(index + 1));
                info.args.remove(index + 1);
                info.args.remove(index);
            }
        }
        if(info.args.contains("2>>")){
            int index = info.args.indexOf("2>>");
            info.stderrAppend = true;
            while(info.args.contains("2>>")){
                index = info.args.indexOf("2>>");
                if(index + 1 >= info.args.size()){
                    throw new IllegalArgumentException("syntax error: expected filename after '2>>'");
                }
                info.stderrFile = new File(info.args.get(index + 1));
                info.args.remove(index + 1);
                info.args.remove(index);
            }
        }
        return info;
    }

    private static void runType(RedirectInfo info){
        if(info.stdoutFile != null){
            try(PrintWriter out = new PrintWriter(info.stdoutFile)){
                for(String s : info.args){
                    if(builtins.contains(s)){
                        out.println(s + " is a shell builtin");
                    }
                    else{
                    String path = findExecutable(s);
                    if(path == null)   out.println(s + ": not found");
                    else    out.println(s + " is " + path); 
                    }
                }
            }
            catch(Exception e){
                System.out.println(e.getMessage());
            }
        }
        else{
            for(String s : info.args){
                if(builtins.contains(s)){
                    System.out.println(s + " is a shell builtin");
                }
                else{
                    String path = findExecutable(s);
                    if(path == null)   System.out.println(s + ": not found");
                    else    System.out.println(s + " is " + path); 
                }
            }
        }
    }

    private static void runExit(){
        String histFile = System.getenv("HISTFILE");
        if(histFile != null){
            historyFileAppend(histFile);
        }
        try{
            terminal.close();
        }
        catch(IOException e){
            System.err.println("warning: failed to close terminal cleanly: " + e.getMessage());
        }
        System.exit(0);
    }

    private static void runPwd(){
        System.out.println(System.getProperty("user.dir"));     //Prints the current working directory (CWD) of your Java program
    }

    private static void runCd(RedirectInfo info){
        String path = info.args.getFirst();
        if(path.startsWith("~")){
            // !!! IMPORTANT
            // '~' is expanded using the HOME environment variable, not Java's user.home property.
            // Real Unix shells use HOME, so use System.getenv("HOME"), not System.getProperty("user.home").

            // For `cd ~`, use System.getenv("HOME").
            // CodeCrafters changes the HOME environment variable during tests.
            // System.getProperty("user.home") may still point to the JVM's original home directory, causing tests to fail.
                    
            path = System.getenv("HOME") + path.substring(1);
        }
        Path current  = Paths.get(System.getProperty("user.dir"));
        Path target = current.resolve(path).normalize();
        PrintWriter err = null;
        try{
            if(info.stderrFile != null){
                err = new PrintWriter(info.stderrFile);
            }
            if(Files.exists(target) && Files.isDirectory(target)){
                System.setProperty("user.dir", target.toString());
            }
            else{
                if(err != null){
                    err.println("cd: " + info.args.getFirst() + ": No such file or directory");
                }
                else{
                    System.err.println("cd: " + info.args.getFirst() + ": No such file or directory");
                }
            }
        }
        catch(Exception e){
            System.err.println(e.getMessage());
        }
        finally{
            if(err != null){
                err.close();
            }
        }
    }

    private static void runEcho(RedirectInfo info){
        // List<String> tokens = tokenize(body);
        // int redirect = reDirectCategoriser(body);
        if(info.stderrFile != null){
            if(info.stderrAppend){
                try(PrintWriter err = new PrintWriter(new FileWriter(info.stderrFile,true))){}
            catch(Exception e){
                System.err.println(e.getMessage());
                return;
            }
            }
            try(PrintWriter err = new PrintWriter(info.stderrFile)){}
            catch(Exception e){
                System.err.println(e.getMessage());
                return;
            }
        }
        if(info.stdoutFile != null){
            if(info.stdoutAppend){
                try(PrintWriter out = new PrintWriter(new FileWriter(info.stdoutFile,true))){
                    for(int i = 0; i < info.args.size(); i++){
                        if(i > 0){
                            out.print(" ");
                        }
                        out.print(info.args.get(i));
                    }
                    out.println();
                }
                catch(Exception e){
                    System.err.println(e.getMessage());
                }
            }
            else{
                try(PrintWriter out = new PrintWriter(info.stdoutFile)){
                    for(int i = 0; i < info.args.size(); i++){
                        if(i > 0){
                            out.print(" ");
                        }
                        out.print(info.args.get(i));
                    }
                    out.println();
                }
                catch(Exception e){
                    System.err.println(e.getMessage());
                }
            }
        }
        else{
            for(int i = 0; i < info.args.size(); i++){
                if(i > 0){
                    System.out.print(" ");
                }
                System.out.print(info.args.get(i));
            }
            System.out.println();
        }
    }

    private static void runComplete(RedirectInfo info){
        String flag = info.args.getFirst();
        info.args.remove(0);
        String path = null;
        String command = null;
        if(flag.equals("-C")){
            command = info.args.getLast();
            path = info.args.getFirst();
            programmableCompletionTrackerMap.put(command, path);
        }
        if(flag.equals("-p")){
            command = info.args.getLast();
            if(programmableCompletionTrackerMap.containsKey(command)){
                System.out.println("complete -C '" +programmableCompletionTrackerMap.get(command) + "' " + command);
            }
            else{
                System.out.println("complete: " + command + ": no completion specification");
            }
        }
        if(flag.equals("-r")){
            command = info.args.getFirst();
            programmableCompletionTrackerMap.remove(command);
        }
    }

    private static void reapAndDisplay(boolean reapOnly){
        List<Integer> justFinished = new ArrayList<>();
        for(Map.Entry<Integer,Job> entry : backgroundJobs.entrySet()){
            Job job = entry.getValue();
            if(!job.process.isAlive()){
                job.status = "Done";
                justFinished.add(entry.getKey());
            }
        }
        if(justFinished.isEmpty() && reapOnly)     return;
    
        int l = backgroundJobs.size();
        int i = 0;
        for(Job job : backgroundJobs.values()){
            if(job.status.equals("Done") || !reapOnly){
                String marker = " ";
                if(i == l - 1)  marker = "+";
                if(i == l - 2)  marker = "-";
                String statusPadded = String.format("%-24s", job.status);
                String command = job.status.equals("Done") ? stripTrailingAmp(job.command) : job.command;
                System.out.println("[" + job.jobNo + "]" + marker + "  " + statusPadded + command);
            }
            i++;
        }
    
        for(Integer key : justFinished){
            backgroundJobs.remove(key);
        }

    }
    private static void reapJobs(){
        reapAndDisplay(true);
    }
    private static void runJobs(){
        reapAndDisplay(false);
    }
    private static String stripTrailingAmp(String s){
        return s.endsWith("&") ? s.substring(0, s.length() - 2) : s;
    }
    private static int nextJobNumber(){
        if(backgroundJobs.isEmpty())   return 1;
        return Collections.max(backgroundJobs.keySet()) + 1;
    }

    private static boolean isValidIdentifier(String name){
        if(name.isEmpty())   return false;
        return name.matches("[A-Za-z_][A-Za-z0-9_]*");
    }
    private static void runDeclare(RedirectInfo info){
        if(info.args.isEmpty()){
            return;
        }

        String flag = info.args.get(0);
        info.args.remove(0);

        if(flag.startsWith("-")){
            switch(flag){
                case "-p":{
                    if(info.args.isEmpty()){
                        return;
                    }
                    String name = info.args.get(0);
                    if(shellVar.containsKey(name)){
                        System.out.println("declare -- " + name + "=\"" + shellVar.get(name) + "\"");
                    }
                    else{
                        System.err.println("declare: " + name + ": not found");
                    }
                    return;
                }
                default:
                    return;
            }
        }
        else{
            int eq = flag.indexOf('=');
            String name = (eq == -1) ? flag : flag.substring(0, eq);
            String value = (eq == -1) ? "" : flag.substring(eq + 1);

            if(isValidIdentifier(name)){
                shellVar.put(name, value);
            }
            else{
                System.err.println("declare: `" + flag + "\': not a valid identifier");
            }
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
                else if((c == '>' && i+1 < ch.length && ch[i+1] != '>') || (c == '1' && i+2 < ch.length && ch[i+1] == '>' && ch[i+2] != '>')){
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
                else if((c == '>' && i + 1 < ch.length && ch[i+1] == '>') || (c == '1' && i + 2 < ch.length && ch[i+1] == '>' && ch[i+2] == '>')){
                    if(c == '1'){
                        i += 2;
                    }
                    else{
                        i++;
                    }
                    if(tokenStarted){
                        tokens.add(sb.toString());
                        sb.setLength(0);
                    }
                    tokens.add(">>");
                    tokenStarted = false;
                    continue;
                }
                else if( c == '2' && i+2 < ch.length && ch[i+1] == '>' && ch[i+2] != '>'){
                    i++;
                    if(tokenStarted){
                        tokens.add(sb.toString());
                        sb.setLength(0);
                    }
                    tokens.add("2>");
                    tokenStarted = false;
                    continue;
                }
                else if( c == '2' && i+2 < ch.length && ch[i+1] == '>' && ch[i+2] == '>'){
                    i += 2;
                    if(tokenStarted){
                        tokens.add(sb.toString());
                        sb.setLength(0);
                    }
                    tokens.add("2>>");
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
                else if(c == '$'){
                    if(i + 1 < ch.length && ch[i+1] == '{'){
                        int j = i + 2;
                        StringBuilder varName = new StringBuilder();
                        while(j < ch.length && ch[j] != '}'){
                            varName.append(ch[j]);
                            j++;
                        }
                        if(j >= ch.length){
                            sb.append(ch, i, ch.length - i);
                            tokenStarted = true;
                            i = ch.length - 1;
                        }
                        else{
                            String value = shellVar.getOrDefault(varName.toString(), "");
                            if(!value.isEmpty()){
                                sb.append(value);
                                tokenStarted = true;
                            }
                            i = j;
                        }
                        continue;
                    }
                    else{
                        int j = i + 1;
                        StringBuilder varName = new StringBuilder();
                        while(j < ch.length && (Character.isLetterOrDigit(ch[j]) || ch[j] == '_')){
                            varName.append(ch[j]);
                            j++;
                        }
                        if(varName.length() == 0){
                            sb.append('$');
                        }
                        else{
                            String value = shellVar.getOrDefault(varName.toString(), "");
                            if(!value.isEmpty()){
                                sb.append(value);
                                tokenStarted = true;
                            }
                            i = j - 1;
                        }
                        continue;
                    }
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
                else if(c == '$'){
                    if(i + 1 < ch.length && ch[i+1] == '{'){
                        int j = i + 2;
                        StringBuilder varName = new StringBuilder();
                        while(j < ch.length && ch[j] != '}'){
                            varName.append(ch[j]);
                            j++;
                        }
                        if(j >= ch.length){
                            sb.append(ch, i, ch.length - i);
                            tokenStarted = true;
                            i = ch.length - 1;
                        }
                        else{
                            String value = shellVar.getOrDefault(varName.toString(), "");
                            if(!value.isEmpty()){
                                sb.append(value);
                                tokenStarted = true;
                            }
                            i = j;
                        }
                        continue;
                    }
                    else{
                        int j = i + 1;
                        StringBuilder varName = new StringBuilder();
                        while(j < ch.length && (Character.isLetterOrDigit(ch[j]) || ch[j] == '_')){
                            varName.append(ch[j]);
                            j++;
                        }
                        if(varName.length() == 0){
                            sb.append('$');
                        }
                        else{
                            String value = shellVar.getOrDefault(varName.toString(), "");
                            if(!value.isEmpty()){
                                sb.append(value);
                                tokenStarted = true;
                            }
                            i = j - 1;
                        }
                        continue;
                    }
                }
                else if(backSlash){
                    if(c == '\\' || c == '"'){
                        backSlash = false;
                        sb.append(c);
                        continue;
                    }//echo "hello\"insidequotes"script\"
                    else{
                        sb.append('\\');
                                // I THINK I SHOULD ADD tokenstarted = true HERE
                        sb.append(c);               // not a recognized escape -> keep both chars literally
                        tokenStarted = true;
                    }
                    backSlash = false;
                    tokenStarted = true;
                    continue;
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

    private static String longestCommonPrefixOfStrings(List<String> values) {
        if (values.isEmpty()) return "";
        String prefix = values.get(0);
        for (String v : values) {
            int i = 0;
            while (i < prefix.length() && i < v.length() && prefix.charAt(i) == v.charAt(i)) {
                i++;
            }
            prefix = prefix.substring(0, i);
        }
        return prefix;
    }
    
    private static List<List<String>> splitPipeline(List<String> tokens){
        List<List<String>> stages = new ArrayList<>();
        List<String> current = new ArrayList<>();
        for(String token : tokens){
            if(token.equals("|")){
                stages.add(current);
                current = new ArrayList<>();
            }
            else{
                current.add(token);
            }
        }
        stages.add(current);
        return stages;
    }
    private static void runPipeline(List<List<String>> stages)throws IOException, InterruptedException{
        // List<ProcessBuilder> builders = new ArrayList<>();
        // for(List<String> stage : stages){
        //     ProcessBuilder pb = new ProcessBuilder(stage);
        //     pb.redirectError(ProcessBuilder.Redirect.INHERIT);
        //     builders.add(pb);
        // }
        // builders.get(0).redirectInput(ProcessBuilder.Redirect.INHERIT);
        // builders.get(builders.size() - 1).redirectOutput(ProcessBuilder.Redirect.INHERIT);
        // List<Process> processes = ProcessBuilder.startPipeline(builders);
        // Process last = processes.get(processes.size() - 1);
        // last.waitFor();
        int n = stages.size();
        PipedOutputStream[] pipeOut = new PipedOutputStream[n - 1];
        PipedInputStream[] pipeIn = new PipedInputStream[n - 1];
        for(int i = 0; i < n - 1; i++){
            pipeOut[i] = new PipedOutputStream();
            pipeIn[i] = new PipedInputStream(pipeOut[i]);
        }

        List<Thread> workers = new ArrayList<>();
        List<Process> processes = new ArrayList<>();

        for(int i = 0; i < n; i++){
            List<String> stageArgs = stages.get(i);
            InputStream stageIn = (i == 0) ? null : pipeIn[i - 1];
            OutputStream stageOut = (i == n - 1) ? null : pipeOut[i];

            if(builtins.contains(stageArgs.get(0))){
                startBuiltinStage(stageArgs, stageIn, stageOut, workers);
            }
            else{
                startExternalStage(stageArgs, stageIn, stageOut, workers, processes);
            }
        }

        for(Process p : processes){
            p.waitFor();
        }
        for(Thread t : workers){
            t.join();
        }
    }
    private static void startBuiltinStage(List<String> args, InputStream in, OutputStream out, List<Thread> workers){
        Thread t = new Thread(() -> {
            PrintStream originalOut = System.out;
            try{
                if(out != null){
                    System.setOut(new PrintStream(out));
                }
                RedirectInfo info = new RedirectInfo();
                info.args = new ArrayList<>(args.subList(1, args.size()));

                String cmd = args.get(0);
                switch (cmd) {
                    case "echo":{
                        runEcho(info);
                        break;
                    }
                    case "type":{
                        runType(info);
                        break;
                    }
                    case "pwd":{
                        runPwd();
                        break;
                    }
                    case "cd":{
                        runCd(info);
                        break;
                    }
                    case "jobs":{
                        runJobs();
                        break;
                    }
                    default: break;
                }
            }
            finally{
                System.out.flush();
                System.setOut(originalOut);
                if(out != null){
                    try{
                        out.close();
                    }
                    catch(IOException ignored){}
                }
            }
        });
        workers.add(t);
        t.start();
    }
    private static void startExternalStage(List<String> args, InputStream in, OutputStream out, List<Thread> workers, List<Process> processes)
    {
        String path = findExecutable(args.get(0));
        if(path == null){
            System.out.println(args.get(0) + ": command not found");
            return;
        }

        List<String> fullArgs = new ArrayList<>(args);
        fullArgs.set(0, path);

        ProcessBuilder pb = new ProcessBuilder(fullArgs);
        pb.redirectInput((in == null) ? ProcessBuilder.Redirect.INHERIT : ProcessBuilder.Redirect.PIPE);
        pb.redirectOutput((out == null) ? ProcessBuilder.Redirect.INHERIT : ProcessBuilder.Redirect.PIPE);
        pb.redirectError(ProcessBuilder.Redirect.INHERIT);

        try{
            Process process = pb.start();
            processes.add(process);

            if(in != null){
                Thread feeder = new Thread(() -> {
                    try(OutputStream processStdin = process.getOutputStream()){
                        byte[] buffer = new byte[8192];
                        int n;
                        while((n = in.read(buffer)) != -1){
                            processStdin.write(buffer, 0, n);
                            processStdin.flush();
                        }
                        // in.transferTo(processStdin);
                    }
                    catch(IOException ignored){}
                });
                workers.add(feeder);
                feeder.start();
            }
            if(out != null){
                Thread drainer = new Thread(() -> {
                    try(InputStream processStdout = process.getInputStream()){
                        processStdout.transferTo(out);
                        out.close();
                    }
                    catch(IOException ignored){}
                });
                workers.add(drainer);
                drainer.start();
            }
        }
        catch(IOException e){
            System.err.println(args.get(0) + ": command not found");
        }
    }

    private static void runHistory(RedirectInfo info){
        int size = info.args.size();
        int I = 0;
        if(size == 1){
            I = Integer.parseInt(info.args.get(0));
            I = history.size() - I;
        }
        else if(size == 2){
            String option = info.args.get(0);
            info.args.remove(0);
            switch(option){
                case "-r":{
                    historyFileRead(info.args.getFirst());
                    return;
                }
                case "-w":{
                    historyFileWrite(info.args.getFirst());
                    return;
                }
                case "-a":{
                    historyFileAppend(info.args.getFirst());
                    return;
                }
                default:{
                    System.err.println("history " + command + ": command not found");
                    return;
                }
            }
        }
        for(int i = I; i < history.size(); i++){
            System.out.println("\t" + (i + 1) + " " + history.get(i));
        }
    }
    private static File historyPathResolver(String path){
        if(path.startsWith("~")){
            path = System.getProperty("HOME") + path.substring(1);
        }
        Path current = Paths.get(System.getProperty("user.dir"));
        return current.resolve(path).normalize().toFile();
    }
    private static void historyFileRead(String path){
        File file = historyPathResolver(path);
        if(!file.exists()){
            System.err.println("history: " + path + ": no suchfile or directory");
            return;
        }
        try(BufferedReader br = new BufferedReader(new FileReader(file))){
            String line;
            while((line = br.readLine()) != null){
                if(!line.isEmpty()){
                    history.add(line);
                }
            }
            lastAppendIndex = history.size();
        }
        catch(IOException e){
            System.err.println("history: " + path + ": " + e.getMessage());
        }
    }
    private static void historyFileWrite(String path){
        File file = historyPathResolver(path);
        if(!file.exists()){
            file = new File(Paths.get(System.getProperty("user.dir")).resolve(path).normalize().toString());
        }
        try(BufferedWriter bw = new BufferedWriter(new FileWriter(file))){
            for(String s : history){
                bw.write(s + "\n");
            }
        }
        catch(IOException e){
            System.err.println("history: " + path + ": " + e.getMessage());
        }
    }
    private static void historyFileAppend(String path){
        File file = historyPathResolver(path);
        try(PrintWriter out = new PrintWriter(new FileWriter(file, true))){
            for(int i = lastAppendIndex; i < history.size(); i++){
                out.println(history.get(i));
            }
            lastAppendIndex = history.size();
        }
        catch(IOException e){
            System.err.println("history: " + path + ": " + e.getMessage());
        }
    }

    // private static int reDirectCategoriser(String command){
    //     List<String> tokens = tokenize(command);
    //     if(tokens.contains(">")){
    //         return 1;       //stdout
    //     }
    //     if(tokens.contains("2>")){
    //         return 2;        //stderr
    //     }
    //     return 0;
    // }

    public static void main(String[] args) throws Exception {
        // Scanner sc = new Scanner(System.in);

        // JLine
        terminal = TerminalBuilder.builder().system(true).build();
        DefaultParser parser = new DefaultParser();
        parser.setEscapeChars(null); // stop the parser from treating \ as an escape char
        parser.setQuoteChars(null);
        LineReader reader = LineReaderBuilder.builder().terminal(terminal).completer(new BuiltinCompleter()).parser(parser).option(LineReader.Option.DISABLE_EVENT_EXPANSION, true).option(LineReader.Option.AUTO_LIST, false).option(LineReader.Option.AUTO_MENU, false).variable(LineReader.BELL_STYLE, "audible").build();    // stop !-history + backslash stripping
        // System.err.println("Terminal type: " + terminal.getType());      (asmi I think)

        //Widget
        // Remaping/Binding tab behaviour = Ctrl + I
        reader.getWidgets().put("custom-tab-complete", () -> {
        ParsedLine pl = parser.parse(reader.getBuffer().toString(), reader.getBuffer().cursor());
        List<Candidate> candidates = new ArrayList<>();
        new BuiltinCompleter().complete(reader, pl, candidates);

        String word = pl.word(); // now needed earlier, for the single-match case too

        if (candidates.isEmpty()) {
            terminal.writer().write(7);
            terminal.writer().flush();
            lastTabWord = null;
            return true;
        }

        if (candidates.size() == 1) {
            Candidate c = candidates.get(0);
            String full = candidates.get(0).value();
            String toInsert = full.substring(word.length());
            if(c.complete()){
                toInsert += " ";
            }
            reader.getBuffer().write(toInsert);
            lastTabWord = null;
            return true;
        }

    // multiple candidates — check longest common prefix first
        List<String> values = new ArrayList<>();
        for (Candidate c : candidates) {
            values.add(c.value());
        }
        String lcp = longestCommonPrefixOfStrings(values);

        if (lcp.length() > word.length()) {
            String remainder = lcp.substring(word.length());
            reader.getBuffer().write(remainder);
            lastTabWord = null;
            return true;
        }

        boolean isRepeat = word.equals(lastTabWord) && reader.getBuffer().cursor() == lastTabCursor;

        if (isRepeat) {
            Collections.sort(values);
            String line = String.join("  ", values);

            terminal.writer().println();
            terminal.writer().println(line);
            terminal.writer().print("$ " + reader.getBuffer().toString());
            terminal.writer().flush();

            lastTabWord = null;
        } else {
            terminal.writer().write(7);
            terminal.writer().flush();
            lastTabWord = word;
            lastTabCursor = reader.getBuffer().cursor();
        }
        return true;
    });

        reader.getKeyMaps().get(LineReader.MAIN).bind(
            new Reference("custom-tab-complete"), KeyMap.ctrl('I')
        );

        String histFile = System.getenv("HISTFILE");
        if(histFile != null){
            historyFileRead(histFile);
        }

        outer:
        while(true){
            // System.out.print("$ ");
            // String command = sc.nextLine();
            reapJobs();
            try{
                command = reader.readLine("$ ");
            }
            catch(UserInterruptException e){
                continue;   //Ctrl+C pressed — just show a new prompt
            }
            catch(EndOfFileException e){
                break;
            }
            command = command.trim();
            if(command.isEmpty())   continue;
            history.add(command);

            List<String> t = tokenize(command);
            if(t.contains("|")){
                List<List<String>> stages = splitPipeline(t);
                try{
                    runPipeline(stages);
                }
                catch (Exception e){
                    System.err.println("pipeline error: " + e.getMessage());
                }
                continue;
            }

            t.remove(0);

            RedirectInfo info;
            try{
                info = parseRedirects(t);
            }
            catch(IllegalArgumentException e){
                System.err.println(e.getMessage());
                continue;
            }
            if(command.equals("exit")){
                runExit();
            }
            else if(command.startsWith("type ")){
                runType(info);
            }
            else if(command.startsWith("echo ")){
                runEcho(info);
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
            else if(command.equals("pwd")){
                runPwd();
            }
            else if(command.startsWith("cd ")){
                runCd(info);
            }
            else if(command.startsWith("complete")){
                runComplete(info);
            }
            else if(command.equals("jobs")){
                runJobs();
            }
            else if(command.startsWith("history")){
                runHistory(info);
            }
            else if(command.startsWith("declare")){
                runDeclare(info);
            }
            else{
                // String[] parts = command.trim().split("\\s+");
                List<String> parts = tokenize(command);
                if(parts.getLast().equals("&")){
                    parts.removeLast();
                    runInBackground(parts);
                    continue;
                }
                String com = parts.getFirst();
                String path = findExecutable(com);
               if(path == null)   System.out.println(command+": command not found");
               else{
                    // parts.set(0, path);
                    // int redicect = reDirectCategoriser(command);
                    info.args.addFirst(path);
                    ProcessBuilder pb = new ProcessBuilder(info.args);  //Prepares information needed to launch another program
                    pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                    if(info.stdoutFile != null){
                        if(info.stdoutAppend){
                            pb.redirectOutput(ProcessBuilder.Redirect.appendTo(info.stdoutFile));
                        }
                        else{
                            pb.redirectOutput(info.stdoutFile);
                        }
                    }
                    else{
                        pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    }
                    if(info.stderrFile != null){
                        if(info.stderrAppend){
                            pb.redirectError(ProcessBuilder.Redirect.appendTo(info.stderrFile));
                        }
                        else{
                            pb.redirectError(info.stderrFile);
                        }
                    }
                    else{
                        info.args.set(0, com);
                        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                    }
                    // if(info.stdoutFile == null && info.stderrFile == null){
                    //     pb.inheritIO();
                    // }
                    // System.err.println(info.args);
                    // System.err.println("cwd = " + System.getProperty("user.dir"));
                    Process process = pb.start();   //Java starts the executable and gives you a Process object
                    process.waitFor();
               }
            }
        }
    }
}