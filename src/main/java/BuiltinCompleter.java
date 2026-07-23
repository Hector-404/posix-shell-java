import org.jline.reader.Candidate;
import org.jline.reader.Completer;
import org.jline.reader.LineReader;
import org.jline.reader.ParsedLine;

import java.io.File;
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

    @Override
    public void complete(LineReader reader, ParsedLine line, List<Candidate> candidates) {
        if (line.wordIndex() != 0) {
            return;
        }
        String word = line.word();
        for (String c : CANDIDATES) {
            if (c.startsWith(word)) {
                // candidates.add(new Candidate(c, c, null, null, null, null, true));
                candidates.add(new Candidate(c, c, null, null, null, null, false));
            }
        }
    }
}