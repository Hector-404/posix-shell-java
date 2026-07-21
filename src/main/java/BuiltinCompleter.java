import org.jline.reader.Candidate;
import org.jline.reader.Completer;
import org.jline.reader.LineReader;
import org.jline.reader.ParsedLine;

import java.util.List;

class BuiltinCompleter implements Completer {

    private static final List<String> CANDIDATES = List.of("echo", "exit");

    @Override
    public void complete(LineReader reader, ParsedLine line, List<Candidate> candidates) {
        if (line.wordIndex() != 0) {
            return;
        }
        String word = line.word();
        for (String c : CANDIDATES) {
            if (c.startsWith(word)) {
                candidates.add(new Candidate(c, c, null, null, null, null, true));
            }
        }
    }
}