package studio.montage.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import studio.montage.app.data.BrandStore

@Composable
fun NewsTools(vm: EditorViewModel) {
    var headline by rememberSaveable { mutableStateOf("") }
    var speaker by rememberSaveable { mutableStateOf("") }
    var role by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(Lang.t("خبر جاهز", "News story"), Lang.t("الهوية: ", "Brand: ") + BrandStore.PAGES[vm.brandPage])
        OutlinedTextField(value = headline, onValueChange = { headline = it },
            label = { Text(Lang.t("عنوان الخبر", "Headline")) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = speaker, onValueChange = { speaker = it }, singleLine = true,
            label = { Text(Lang.t("اسم المتحدث (اختياري)", "Speaker (optional)")) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = role, onValueChange = { role = it }, singleLine = true,
            label = { Text(Lang.t("صفته (اختياري)", "Role (optional)")) }, modifier = Modifier.fillMaxWidth())
        BtnRow(Lang.t("اعمل الخبر", "Build story") to { vm.makeNews(headline, speaker, role) },
               Lang.t("شريط المتحدث بس", "Speaker strip only") to { vm.addSpeaker(speaker, role) })
    }
}
