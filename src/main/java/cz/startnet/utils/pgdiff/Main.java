/**
 * Copyright 2006 StartNet s.r.o.
 *
 * Distributed under MIT license
 */
package cz.startnet.utils.pgdiff;

import cz.startnet.utils.pgdiff.web.WebServer;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.UnsupportedEncodingException;

/**
 * Compares two PostgreSQL dumps and outputs information about differences in
 * the database schemas.
 *
 * @author fordfrog
 */
public class Main {

    /**
     * APgDiff main method.
     *
     * @param args the command line arguments
     *
     * @throws UnsupportedEncodingException Thrown if unsupported output
     *                                      encoding has been encountered.
     */
    public static void main(final String[] args)
            throws UnsupportedEncodingException {
        @SuppressWarnings("UseOfSystemOutOrSystemErr")
        final PrintWriter writer = new PrintWriter(System.out, true);
        final PgDiffArguments arguments = new PgDiffArguments();

        if (arguments.parse(writer, args)) {
            if (arguments.isWebServer()) {
                try {
                    new WebServer(arguments.getPort()).start();
                } catch (final Exception ex) {
                    writer.println("Failed to start web server: " + ex.getMessage());
                }
            } else {
                @SuppressWarnings("UseOfSystemOutOrSystemErr")
                final PrintWriter encodedWriter = new PrintWriter(
                        new OutputStreamWriter(
                        System.out, arguments.getOutCharsetName()));
                PgDiff.createDiff(encodedWriter, arguments);
                encodedWriter.close();
            }
        }

        writer.close();
    }

    /**
     * Creates a new Main object.
     */
    private Main() {
    }
}
