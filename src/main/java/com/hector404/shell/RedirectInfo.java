package com.hector404.shell;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class RedirectInfo {
    List<String> args;
    File stdoutFile;
    File stderrFile;
    boolean stdoutAppend;
    boolean stderrAppend;
    RedirectInfo(){
        args = new ArrayList<>();
        stdoutFile = null;
        stderrFile = null;
        stdoutAppend = false;
        stderrAppend = false;
    }
}
