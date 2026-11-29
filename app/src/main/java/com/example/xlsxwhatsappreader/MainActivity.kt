package com.example.xlsxwhatsappreader

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.poi.ss.usermodel.DataFormatter
import org.apache.poi.ss.usermodel.WorkbookFactory

class MainActivity : AppCompatActivity() {

    private lateinit var toolbar: MaterialToolbar
    private lateinit var sheetTabLayout: TabLayout
    private lateinit var searchInput: EditText
    private lateinit var progressBar: ProgressBar
    private lateinit var emptyStateLayout: LinearLayout
    private lateinit var horizontalScrollView: HorizontalScrollView
    private lateinit var recyclerView: RecyclerView

    private val adapter = ExcelTableAdapter()
    private var parsedSheets: List<Pair<String, List<List<String>>>> = emptyList()

    private val openFileLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { loadExcelFromUri(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        toolbar = findViewById(R.id.toolbar)
        sheetTabLayout = findViewById(R.id.sheetTabLayout)
        searchInput = findViewById(R.id.searchInput)
        progressBar = findViewById(R.id.progressBar)
        emptyStateLayout = findViewById(R.id.emptyStateLayout)
        horizontalScrollView = findViewById(R.id.horizontalScrollView)
        recyclerView = findViewById(R.id.recyclerView)

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        findViewById<Button>(R.id.btnPickFile).setOnClickListener {
            openFileLauncher.launch(
                arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
            )
        }

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                adapter.filter(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        sheetTabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                val index = tab?.position ?: return
                if (index in parsedSheets.indices) {
                    adapter.submitData(parsedSheets[index].second)
                }
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })

        handleIncomingIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        val uri: Uri? = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
            }
            else -> null
        }

        if (uri != null) {
            loadExcelFromUri(uri)
        }
    }

    private fun loadExcelFromUri(uri: Uri) {
        emptyStateLayout.visibility = View.GONE
        horizontalScrollView.visibility = View.GONE
        progressBar.visibility = View.VISIBLE

        toolbar.title = resolveFileName(uri)

        lifecycleScope.launch {
            try {
                val sheets = withContext(Dispatchers.IO) {
                    parseWorkbook(uri)
                }

                progressBar.visibility = View.GONE

                if (sheets.isEmpty()) {
                    emptyStateLayout.visibility = View.VISIBLE
                    Toast.makeText(this@MainActivity, "Workbook is empty.", Toast.LENGTH_SHORT).show()
                    return@launch
                }

                parsedSheets = sheets
                setupTabs(sheets)
                adapter.submitData(sheets[0].second)

                searchInput.setText("")
                searchInput.visibility = View.VISIBLE
                horizontalScrollView.visibility = View.VISIBLE

            } catch (e: Exception) {
                progressBar.visibility = View.GONE
                emptyStateLayout.visibility = View.VISIBLE
                Toast.makeText(
                    this@MainActivity,
                    "Unable to read XLSX file: ${e.localizedMessage}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun parseWorkbook(uri: Uri): List<Pair<String, List<List<String>>>> {
        val result = mutableListOf<Pair<String, List<List<String>>>>()
        val formatter = DataFormatter()

        contentResolver.openInputStream(uri)?.use { inputStream ->
            val workbook = WorkbookFactory.create(inputStream)
            val evaluator = workbook.creationHelper.createFormulaEvaluator()

            for (s in 0 until workbook.numberOfSheets) {
                val sheet = workbook.getSheetAt(s)
                val rowsList = mutableListOf<List<String>>()
                val maxCols = (0..sheet.lastRowNum).maxOfOrNull { rIdx ->
                    sheet.getRow(rIdx)?.lastCellNum?.toInt() ?: 0
                } ?: 0

                for (r in 0..sheet.lastRowNum) {
                    val row = sheet.getRow(r)
                    val cells = MutableList(maxCols) { c ->
                        val cell = row?.getCell(c)
                        if (cell == null) "" else formatter.formatCellValue(cell, evaluator)
                    }
                    if (cells.any { it.isNotBlank() }) {
                        rowsList.add(cells)
                    }
                }
                result.add(sheet.sheetName to rowsList)
            }
            workbook.close()
        } ?: throw IllegalStateException("Could not open file stream from WhatsApp.")

        return result
    }

    private fun setupTabs(sheets: List<Pair<String, List<List<String>>>>) {
        sheetTabLayout.removeAllTabs()
        if (sheets.size > 1) {
            sheetTabLayout.visibility = View.VISIBLE
            sheets.forEach { (name, _) ->
                sheetTabLayout.addTab(sheetTabLayout.newTab().setText(name))
            }
        } else {
            sheetTabLayout.visibility = View.GONE
        }
    }

    private fun resolveFileName(uri: Uri): String {
        var name = "Spreadsheet.xlsx"
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex != -1 && cursor.moveToFirst()) {
                name = cursor.getString(nameIndex) ?: name
            }
        }
        return name
    }
}
