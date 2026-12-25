// app/src/main/java/com/prince/studio/abc/MainActivity.java
package com.prince.studio.abc;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.view.View;
import android.webkit.MimeTypeMap;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final int REQ_STORAGE = 1001;

    private TextView tvPath;
    private Button btnBack, btnNew, btnSearch, btnPaste;
    private ListView listView;

    private File rootDir;
    private File currentDir;
    private ArrayList<File> fileList = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    private File clipboardFile = null;
    private boolean isCutOperation = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvPath = findViewById(R.id.tvPath);
        btnBack = findViewById(R.id.btnBack);
        btnNew = findViewById(R.id.btnNew);
        btnSearch = findViewById(R.id.btnSearch);
        btnPaste = findViewById(R.id.btnPaste);
        listView = findViewById(R.id.listView);

        rootDir = Environment.getExternalStorageDirectory();
        currentDir = rootDir;

        btnBack.setOnClickListener(v -> goBack());
        btnNew.setOnClickListener(v -> showCreateDialog());
        btnSearch.setOnClickListener(v -> showSearchDialog());
        btnPaste.setOnClickListener(v -> performPaste());

        listView.setOnItemClickListener((parent, view, position, id) -> {
            File selected = fileList.get(position);
            if (selected.isDirectory()) {
                loadDirectory(selected);
            } else {
                openFile(selected);
            }
        });

        listView.setOnItemLongClickListener((parent, view, position, id) -> {
            File selected = fileList.get(position);
            showFileOptionsDialog(selected);
            return true;
        });

        checkAndRequestPermissions();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hasStoragePermission()) {
            loadDirectory(currentDir);
        }
    }

    private boolean hasStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        } else {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        }
    }

    private void checkAndRequestPermissions() {
        if (hasStoragePermission()) {
            loadDirectory(rootDir);
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                    intent.setData(Uri.parse("package:" + getPackageName()));
                    startActivity(intent);
                } catch (Exception e) {
                    Intent intent = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                    startActivity(intent);
                }
            } else {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE},
                        REQ_STORAGE);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_STORAGE && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            loadDirectory(rootDir);
        } else {
            Toast.makeText(this, "Storage permission is required", Toast.LENGTH_LONG).show();
        }
    }

    private void loadDirectory(File dir) {
        if (dir == null || !dir.exists() || !dir.isDirectory()) return;
        currentDir = dir;
        tvPath.setText(currentDir.getAbsolutePath());

        fileList.clear();
        ArrayList<String> displayNames = new ArrayList<>();

        File[] files = dir.listFiles();
        if (files != null) {
            Arrays.sort(files, (f1, f2) -> {
                if (f1.isDirectory() && !f2.isDirectory()) return -1;
                if (!f1.isDirectory() && f2.isDirectory()) return 1;
                return f1.getName().compareToIgnoreCase(f2.getName());
            });

            for (File f : files) {
                fileList.add(f);
                if (f.isDirectory()) {
                    displayNames.add("[Folder] " + f.getName());
                } else {
                    displayNames.add("[File] " + f.getName() + " (" + formatSize(f.length()) + ")");
                }
            }
        }

        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, displayNames);
        listView.setAdapter(adapter);
    }

    private void goBack() {
        if (currentDir != null && !currentDir.getAbsolutePath().equals(rootDir.getAbsolutePath()) && currentDir.getParentFile() != null) {
            loadDirectory(currentDir.getParentFile());
        } else {
            Toast.makeText(this, "Already at root storage", Toast.LENGTH_SHORT).show();
        }
    }

    private void showCreateDialog() {
        String[] options = {"New Folder", "New File"};
        new AlertDialog.Builder(this)
                .setTitle("Create")
                .setItems(options, (dialog, which) -> {
                    boolean isFolder = (which == 0);
                    EditText et = new EditText(this);
                    et.setHint(isFolder ? "Folder name" : "file.txt");
                    new AlertDialog.Builder(this)
                            .setTitle(isFolder ? "New Folder" : "New File")
                            .setView(et)
                            .setPositiveButton("Create", (d, w) -> {
                                String name = et.getText().toString().trim();
                                if (name.isEmpty()) return;
                                File target = new File(currentDir, name);
                                try {
                                    boolean ok = isFolder ? target.mkdir() : target.createNewFile();
                                    Toast.makeText(this, ok ? "Created" : "Failed", Toast.LENGTH_SHORT).show();
                                    loadDirectory(currentDir);
                                } catch (IOException e) {
                                    Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                }
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                })
                .show();
    }

    private void showSearchDialog() {
        EditText et = new EditText(this);
        et.setHint("Enter name to search");
        new AlertDialog.Builder(this)
                .setTitle("Search in " + currentDir.getName())
                .setView(et)
                .setPositiveButton("Search", (d, w) -> {
                    String query = et.getText().toString().trim().toLowerCase();
                    if (query.isEmpty()) {
                        loadDirectory(currentDir);
                        return;
                    }
                    ArrayList<File> found = new ArrayList<>();
                    ArrayList<String> names = new ArrayList<>();
                    File[] files = currentDir.listFiles();
                    if (files != null) {
                        for (File f : files) {
                            if (f.getName().toLowerCase().contains(query)) {
                                found.add(f);
                                names.add((f.isDirectory() ? "[Folder] " : "[File] ") + f.getName());
                            }
                        }
                    }
                    fileList = found;
                    adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names);
                    listView.setAdapter(adapter);
                    Toast.makeText(this, found.size() + " items found", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Reset", (d, w) -> loadDirectory(currentDir))
                .show();
    }

    private void showFileOptionsDialog(File file) {
        String[] options = {"Open", "Rename", "Copy", "Cut (Move)", "Share", "Properties", "Delete"};
        new AlertDialog.Builder(this)
                .setTitle(file.getName())
                .setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            if (file.isDirectory()) loadDirectory(file);
                            else openFile(file);
                            break;
                        case 1:
                            showRenameDialog(file);
                            break;
                        case 2:
                            clipboardFile = file;
                            isCutOperation = false;
                            btnPaste.setVisibility(View.VISIBLE);
                            Toast.makeText(this, "Copied: " + file.getName(), Toast.LENGTH_SHORT).show();
                            break;
                        case 3:
                            clipboardFile = file;
                            isCutOperation = true;
                            btnPaste.setVisibility(View.VISIBLE);
                            Toast.makeText(this, "Cut: " + file.getName(), Toast.LENGTH_SHORT).show();
                            break;
                        case 4:
                            if (!file.isDirectory()) shareFile(file);
                            else Toast.makeText(this, "Cannot share a folder", Toast.LENGTH_SHORT).show();
                            break;
                        case 5:
                            showPropertiesDialog(file);
                            break;
                        case 6:
                            confirmDelete(file);
                            break;
                    }
                })
                .show();
    }

    private void showRenameDialog(File file) {
        EditText et = new EditText(this);
        et.setText(file.getName());
        new AlertDialog.Builder(this)
                .setTitle("Rename")
                .setView(et)
                .setPositiveButton("Rename", (d, w) -> {
                    String newName = et.getText().toString().trim();
                    if (newName.isEmpty()) return;
                    File dest = new File(file.getParentFile(), newName);
                    boolean ok = file.renameTo(dest);
                    Toast.makeText(this, ok ? "Renamed" : "Rename failed", Toast.LENGTH_SHORT).show();
                    loadDirectory(currentDir);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void performPaste() {
        if (clipboardFile == null || !clipboardFile.exists()) {
            btnPaste.setVisibility(View.GONE);
            return;
        }
        File dest = new File(currentDir, clipboardFile.getName());
        try {
            if (isCutOperation) {
                boolean moved = clipboardFile.renameTo(dest);
                if (!moved) {
                    copyRecursive(clipboardFile, dest);
                    deleteRecursive(clipboardFile);
                }
                Toast.makeText(this, "Moved successfully", Toast.LENGTH_SHORT).show();
            } else {
                copyRecursive(clipboardFile, dest);
                Toast.makeText(this, "Copied successfully", Toast.LENGTH_SHORT).show();
            }
            clipboardFile = null;
            btnPaste.setVisibility(View.GONE);
            loadDirectory(currentDir);
        } catch (IOException e) {
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void copyRecursive(File src, File dst) throws IOException {
        if (src.isDirectory()) {
            if (!dst.exists()) dst.mkdirs();
            File[] children = src.listFiles();
            if (children != null) {
                for (File child : children) {
                    copyRecursive(child, new File(dst, child.getName()));
                }
            }
        } else {
            try (FileInputStream in = new FileInputStream(src);
                 FileOutputStream out = new FileOutputStream(dst)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) {
                    out.write(buf, 0, len);
                }
            }
        }
    }

    private void confirmDelete(File file) {
        new AlertDialog.Builder(this)
                .setTitle("Delete " + file.getName() + "?")
                .setMessage("This action cannot be undone.")
                .setPositiveButton("Delete", (d, w) -> {
                    boolean ok = deleteRecursive(file);
                    Toast.makeText(this, ok ? "Deleted" : "Delete failed", Toast.LENGTH_SHORT).show();
                    loadDirectory(currentDir);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private boolean deleteRecursive(File file) {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        return file.delete();
    }

    private void openFile(File file) {
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".provider", file);
            String mime = getMimeType(file.getName());
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, mime);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No app found to open this file", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Error opening file: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void shareFile(File file) {
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".provider", file);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType(getMimeType(file.getName()));
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, "Share " + file.getName()));
        } catch (Exception e) {
            Toast.makeText(this, "Share error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void showPropertiesDialog(File file) {
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault());
        String info = "Name: " + file.getName()
                + "\nPath: " + file.getAbsolutePath()
                + "\nType: " + (file.isDirectory() ? "Folder" : "File")
                + "\nSize: " + (file.isDirectory() ? "Folder" : formatSize(file.length()))
                + "\nLast Modified: " + sdf.format(new Date(file.lastModified()));
        new AlertDialog.Builder(this)
                .setTitle("Properties")
                .setMessage(info)
                .setPositiveButton("OK", null)
                .show();
    }

    private String getMimeType(String fileName) {
        String ext = "";
        int dot = fileName.lastIndexOf('.');
        if (dot >= 0 && dot < fileName.length() - 1) {
            ext = fileName.substring(dot + 1).toLowerCase();
        }
        String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
        return mime != null ? mime : "*/*";
    }

    private String formatSize(long bytes) {
        if (bytes <= 0) return "0 B";
        final String[] units = new String[]{"B", "KB", "MB", "GB", "TB"};
        int digitGroups = (int) (Math.log10(bytes) / Math.log10(1024));
        return new DecimalFormat("#,##0.#").format(bytes / Math.pow(1024, digitGroups)) + " " + units[digitGroups];
    }

    @Override
    public void onBackPressed() {
        if (currentDir != null && !currentDir.getAbsolutePath().equals(rootDir.getAbsolutePath())) {
            goBack();
        } else {
            super.onBackPressed();
        }
    }
}