import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class RedirectInfo {
    List<String> args;
    File stdoutFile;
    File stderrFile;
    RedirectInfo(){
        args = new ArrayList<>();
        stdoutFile = null;
        stderrFile = null;
    }
}
