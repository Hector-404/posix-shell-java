package com.hector404.shell;

public class Job {
    int jobNo;
    Process process;
    String command;
    String status;

    Job(int jobNo, Process process, String command, String status){
        this.jobNo = jobNo;
        this.process = process;
        this.command = command;
        this.status = status;
    }

    long pid(){
        return process.pid();
    }
}
