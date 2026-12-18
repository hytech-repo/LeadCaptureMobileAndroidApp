package com.eva.lead.capture.utils

import android.content.Context
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.google.gson.Gson
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.FileWriter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FileUtils {
    companion object {

        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp", "heic")
        private val AUDIO_EXTENSIONS = setOf("m4a", "mp3", "aac", "wav", "ogg", "3gp")
        private val gson = Gson()

        fun getLeadFolder(context: Context, leadLocalId: String): File {
            val leadsRoot = context.getExternalFolderPath("leads")
            val leadFolder = File(leadsRoot, leadLocalId)
            if (!leadFolder.exists()) {
                leadFolder.mkdirs()
            }
            return leadFolder
        }

        fun moveFileToLeadFolder(context: Context, sourceFile: File, leadLocalId: String): File {
            if (!sourceFile.exists() || leadLocalId.isBlank()) return sourceFile
            val destFolder = getLeadFolder(context, leadLocalId)
            if (sourceFile.parentFile?.absolutePath == destFolder.absolutePath) return sourceFile

            val destFile = File(destFolder, sourceFile.name)
            return try {
                if (sourceFile.renameTo(destFile)) {
                    destFile
                } else {
                    sourceFile.copyTo(destFile, overwrite = true)
                    sourceFile.delete()
                    destFile
                }
            } catch (_: Exception) {
                sourceFile
            }
        }

        fun isImageFile(fileName: String): Boolean {
            return fileName.substringAfterLast('.', "").lowercase() in IMAGE_EXTENSIONS
        }

        fun isAudioFile(fileName: String): Boolean {
            return fileName.substringAfterLast('.', "").lowercase() in AUDIO_EXTENSIONS
        }

        fun createZipFileOfLeads(
            context: Context,
            leadList: List<EvaLeadData>?,
            zipFileName: String = "exported_leads.zip"
        ): File? {
            if (leadList.isNullOrEmpty()) return null

            val filesToZip = collectLeadFilesForZip(context, leadList)
            if (filesToZip.isEmpty()) return null

            return try {
                val exportDir = context.getExternalFolderPath("exports")
                val zipFile = File(exportDir, zipFileName)
                if (zipFile.exists()) {
                    zipFile.delete()
                }

                ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
                    val buffer = ByteArray(8 * 1024)
                    for ((entryPath, file) in filesToZip) {
                        if (!file.exists() || !file.isFile) continue
                        FileInputStream(file).use { fis ->
                            zos.putNextEntry(ZipEntry(entryPath))
                            var length: Int
                            while (fis.read(buffer).also { length = it } > 0) {
                                zos.write(buffer, 0, length)
                            }
                            zos.closeEntry()
                        }
                    }
                }
                zipFile
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }

        private fun collectLeadFilesForZip(
            context: Context,
            leadList: List<EvaLeadData>,
        ): List<Pair<String, File>> {
            val entries = mutableListOf<Pair<String, File>>()
            val seenEntryPaths = hashSetOf<String>()

            fun addEntry(entryPath: String, file: File) {
                if (file.exists() && file.isFile && seenEntryPaths.add(entryPath)) {
                    entries.add(entryPath to file)
                }
            }

            exportLeadsToCSV(context, leadList)?.let { csvFile ->
                addEntry(csvFile.name, csvFile)
            }

            val legacyImageDir = context.getExternalFolderPath("clicked_image")
            val legacyAudioDir = context.getExternalFolderPath("recording")

            for (lead in leadList) {
                val leadKey = lead.leadLocalId.ifBlank {
                    lead.leadUniqueId ?: lead.id?.toString() ?: "lead"
                }
                val leadFolder = lead.leadLocalId.takeIf { it.isNotBlank() }?.let {
                    File(context.getExternalFolderPath("leads"), it)
                }

                // Collect declared images
                lead.imageFileNames
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    ?.forEach { imageName ->
                        resolveExistingFile(imageName, leadFolder, legacyImageDir)?.let { file ->
                            addEntry("leads/$leadKey/${file.name}", file)
                        }
                    }

                // Collect declared audio
                lead.audioFilePath
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { audioName ->
                        resolveExistingFile(audioName, leadFolder, legacyAudioDir)?.let { file ->
                            addEntry("leads/$leadKey/${file.name}", file)
                        }
                    }

                // Include any additional media files inside the lead's folder
                if (leadFolder != null && leadFolder.exists() && leadFolder.isDirectory) {
                    leadFolder.listFiles()
                        ?.filter { it.isFile && (isImageFile(it.name) || isAudioFile(it.name)) }
                        ?.forEach { file ->
                            addEntry("leads/$leadKey/${file.name}", file)
                        }
                }
            }

            return entries
        }

        private fun resolveExistingFile(
            pathOrName: String,
            leadFolder: File?,
            legacyDir: File,
        ): File? {
            val direct = File(pathOrName)
            if (direct.exists() && direct.isFile) return direct
            val fileName = direct.name
            if (leadFolder != null) {
                val inLeadFolder = File(leadFolder, fileName)
                if (inLeadFolder.exists() && inLeadFolder.isFile) return inLeadFolder
            }
            val inLegacyDir = File(legacyDir, fileName)
            return inLegacyDir.takeIf { it.exists() && it.isFile }
        }

        fun exportLeadsToCSV(mContext: Context, leadList: List<EvaLeadData>?): File? {
            if (leadList.isNullOrEmpty()) return null

            return try {
                val exportDir = mContext.getExternalFolderPath("export")
                val csvFile = File(exportDir, "leads_${System.currentTimeMillis()}.csv")
                FileWriter(csvFile).use { writer ->
                    writer.append(buildLeadsCsvContent(leadList))
                    writer.flush()
                }
                csvFile
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }

        internal fun buildLeadsCsvContent(leadList: List<EvaLeadData>): String {
            val sb = StringBuilder()
            sb.append(
                "id,lead_id,lead_local_id,lead_unique_id,tag,first_name,last_name,email,phone," +
                    "designation,company_name,lead_source,notes,field_detail,quick_notes," +
                    "questions_answers,images,audio_file,captured_at,captured_by," +
                    "created_at,updated_at,timestamp,is_sync\n"
            )

            for (lead in leadList.reversed()) {
                val fieldDetailJson = lead.fieldDetail?.takeIf { it.isNotEmpty() }?.let { gson.toJson(it) }
                val quickNotesJson = lead.quickNoteJson?.takeIf { it.isNotEmpty() }?.let { gson.toJson(it) }
                val answersJson = lead.answerJson?.takeIf { it.isNotEmpty() }?.let { gson.toJson(it) }

                val row = listOf(
                    lead.id?.toString(),
                    lead.leadId?.toString(),
                    lead.leadLocalId,
                    lead.leadUniqueId,
                    lead.tag,
                    lead.firstName,
                    lead.lastName,
                    lead.email,
                    lead.phone,
                    lead.designation,
                    lead.companyName,
                    lead.leadSource,
                    lead.notes,
                    fieldDetailJson,
                    quickNotesJson,
                    answersJson,
                    lead.imageFileNames,
                    lead.audioFilePath,
                    lead.captureAt,
                    lead.capturedBy,
                    lead.createdAt,
                    lead.updatedAt,
                    lead.timestamp?.toString(),
                    lead.isSync.toString(),
                )
                sb.append(row.joinToString(",") { escapeCsv(it) })
                sb.append('\n')
            }

            return sb.toString()
        }

        internal fun escapeCsv(value: String?): String {
            val raw = value.orEmpty()
            val needsQuotes = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
            if (!needsQuotes) return raw
            return "\"${raw.replace("\"", "\"\"")}\""
        }
    }
}
