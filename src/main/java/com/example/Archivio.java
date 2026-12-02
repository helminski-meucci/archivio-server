package com.example;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class Archivio extends Thread {
    private Socket s;
    private static String[][] TIPI = {
        {"txt", "text/plain; charset=utf-8"},
        {"md",  "text/markdown; charset=utf-8"},
        {"csv", "text/csv; charset=utf-8"},
    };

    public Archivio(Socket s) {
        this.s = s;
    }

    public void run() {
        try {
            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8),
                    true);

            String cmd = in.readLine();
            if(cmd == null) s.close();

            String[] parts = cmd.trim().split("\\s+");
            
            if (cmd.isEmpty() || parts.length != 2 || !validateName(parts[1])) {
                reply(out, Status.S400, null, null);
            } else if (!parts[0].equals("LEGGI")) {
                reply(out, Status.S501, parts[0], null);
            } else {
                File cartella = new File("documenti");
                Object[] res = validateExtension(cartella, parts[1]);

                if (res != null) {
                    if(res[0].equals("EXTERR")){
                        reply(out, Status.S400, null, null);
                    }else{
                        File file = (File) res[0];
                        System.out.println(file.getAbsolutePath()); 
                        try (BufferedReader lettoreFile = new BufferedReader(
                                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
                            byte[] dati = Files.readAllBytes(file.toPath());
                            String contenuto = new String(dati, StandardCharsets.UTF_8);
                            reply(out, Status.S200, null, new Object[]{(String) res[1], dati.length, contenuto});
                        } catch (IOException e) {
                            reply(out, Status.S500, null, null);
                            e.printStackTrace();
                        }
                    }
                } else {
                    reply(out, Status.S404, parts[1], null);
                }
            }
            
            s.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private enum Status{
        S200("200 OK"),
        S400("400 Bad Request"),
        S404("404 Not Found"),
        S500("500 Internal Server Error"),
        S501("501 Not Implemeneted");

        private String msg;
        private Status(String msg) { this.msg = msg; }
        public String message() { return msg; }
    }
    
    public void reply(PrintWriter out, Status code, String context, Object[] data200){
        String statusmsg = code.message(), ctype, content;
        int length;
        if(!code.equals(Status.S200)){
            ctype = "Content-Type: " + TIPI[0][1];
            switch(code){
                case S400: content = "La sintassi per questa richiesta è errata."; break;
                case S404: content = "Il file \"" + context + "\" non esiste."; break;
                case S500: content = "Si è verificato un errore nella risoluzione della richiesta. Riprova più tardi."; break;
                case S501: content = "Il commando \"" + context + "\" non esiste."; break;
                default: content = ""; break;
            }
            length = content.getBytes().length;
        }else{
            ctype = (String) data200[0];
            length = (int) data200[1];
            content = (String) data200[2];
        }
        out.println(statusmsg);
        out.println("Content-Type: " + ctype); 
        out.println("Content-Length: " + length);
        out.println();
        out.print(content);
        out.flush();
    }
    
    public boolean validateName(String filename) {
        String[] notallow = { "\\", "/", "..", " " };
        for (String c : notallow) {
            if (filename.contains(c)) return false;
        }
        return true;
    }

    public Object[] validateExtension(File cartella, String filename) {
        for(String[] e : TIPI){
            File file = new File(cartella, filename + "." + e[0]);
            if(file.isFile()) return new Object[]{file, e[1]};
        }
        File file = new File(cartella, filename);
        if(file.isFile()) return new Object[]{"EXTERR"};

        return null;
    }

}
