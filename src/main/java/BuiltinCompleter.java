import org.jline.reader.Candidate;
import org.jline.reader.Completer;
import org.jline.reader.LineReader;
import org.jline.reader.ParsedLine;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

class BuiltinCompleter implements Completer {

    private static List<String> CANDIDATES = getExecutablesFromPATH();

    private static List<String> getExecutablesFromPATH(){
        List<String> l = new ArrayList<>();
        String path = System.getenv("PATH");
        if(path == null)    return l;
        String[] dir = path.split(File.pathSeparator);
        for(String d : dir){
            File folder = new File(d);
            File[] files = folder.listFiles();
            if(files == null)   continue;
            for(File file : files){
                if(file.isFile() && file.canExecute()){
                    l.add(file.getName());
                }
            }
        }
        l.add("exit");
        return l;
    }

    private void completeFileName(String prefix, List<Candidate> candidates){
        int lastSlash = prefix.lastIndexOf('/');
        String word = prefix;;
        String dirPart = "";
        if(lastSlash != -1){
            dirPart = prefix.substring(0,lastSlash + 1);
            word = prefix.substring(lastSlash + 1);
        }
        File dir = dirPart.isEmpty() ? new File(System.getProperty("user.dir")) : new File(System.getProperty("user.dir"), dirPart);
        File[] entries = dir.listFiles();
        if(entries == null)     return;
        for(File entry : entries){
            String name = entry.getName();
            if(name.startsWith(word)){
                String full = dirPart + name;
                if(entry.isDirectory()){
                    full += "/";
                    candidates.add(new Candidate(full, full, null, null, null, null, false));
                }
                else{
                    candidates.add(new Candidate(full, full, null, null, null, null, true));
                }
            }
        }
    }

    private void runCompleterScript(String script, String command, String currWord, String prevWord, String completeLine, int cursorPos, List<Candidate> candidates){
        File file = new File(script);
        if(!file.exists() || !file.canExecute()){
            return;
        }
        try{
            ProcessBuilder pb = new ProcessBuilder(file.getAbsolutePath(), command, currWord, prevWord);
            //Setting up custom Environment Variables before Starting the process because some programms need them
            pb.environment().put("COMP_LINE", completeLine);
            pb.environment().put("COMP_POINT", String.valueOf(cursorPos));
            Process process = pb.start();
            BufferedReader br = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line = br.readLine();
            process.waitFor();
            while((line = br.readLine()) != null){
                candidates.add(new Candidate(line, line, null, null, null, null, true));
            }
        }
        catch(IOException | InterruptedException e){}
    }

    @Override
    public void complete(LineReader reader, ParsedLine line, List<Candidate> candidates) {
        String word = line.word();
        if (line.wordIndex() == 0){
            for (String c : CANDIDATES) {
               if (c.startsWith(word)) {
                    candidates.add(new Candidate(c, c, null, null, null, null, true));
                    // candidates.add(new Candidate(c, c, null, null, null, null, false));
               }
            }
        }
        else{
            String command = line.words().get(0);
            String script = Main.programmableCompletionTrackerMap.get(command);
            if(script != null){
                String completeLine = line.line();
                int cursorPos = line.line().substring(0, line.cursor()) //Substring from 0 index to current cursor position
                .getBytes(StandardCharsets.UTF_8).length;   // Convert substring to Standard UTF 8 representation = byte array -> it's length
                String prevWord = (line.wordIndex() >= 2) ? line.words().get(line.wordIndex() - 1) : "";
                runCompleterScript(script, command, word, prevWord, completeLine, cursorPos, candidates);
            }
            else{
                completeFileName(word,candidates);
            }
        }
    }
}