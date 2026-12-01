package com.example.ajudacidado.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.example.ajudacidado.BuildConfig
import com.example.ajudacidado.data.local.DatabaseProvider
import com.example.ajudacidado.data.remote.AssistenteHttp
import com.example.ajudacidado.data.repository.DemandaContaRepository
import com.example.ajudacidado.domain.model.*
import com.example.ajudacidado.ui.components.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

@Composable fun AppAutenticado(conta: ContaViewModel, repositorio: (String) -> DemandaContaRepository) {
    val usuario by conta.usuario.collectAsState()
    val operacao by conta.operacao.collectAsState()
    var acesso by remember { mutableIntStateOf(0) }
    LaunchedEffect(usuario?.uid) { acesso = 0 }
    val rede = redeDisponivel()
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            if (BuildConfig.DEBUG && BuildConfig.FIREBASE_EMULATORS)
                Text("Firebase Emulator Suite: ambiente local de testes.", Modifier.padding(12.dp))
            if (!conta.configurado) Text("Firebase não configurado. Login e cadastro indisponíveis; nenhum acesso foi simulado.",
                Modifier.padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
            if (!rede) Text("Sem conexão. Demandas da conta continuam no dispositivo; envios aguardam rede.",
                Modifier.padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite })
            val atual = usuario
            if (atual == null) {
                BackHandler(enabled = acesso != 0 && !operacao.ocupado) { acesso = 0; conta.limparMensagem() }
                when (acesso) {
                    1 -> TelaCriarConta(conta, operacao) { acesso = 0; conta.limparMensagem() }
                    2 -> TelaRecuperarConta(conta, operacao) { acesso = 0; conta.limparMensagem() }
                    else -> {
                        MensagemConta(operacao)
                        TelaLogin(conta::entrar, { acesso = 1; conta.limparMensagem() }, { acesso = 2; conta.limparMensagem() },
                            operacao.ocupado, conta.configurado, rolagem = true)
                    }
                }
            } else key(atual.uid) {
                val repository = remember(atual.uid) { repositorio(atual.uid) }
                AreaConta(atual, conta, operacao, repository)
            }
        }
    }
}

@Composable private fun AreaConta(usuario: UsuarioConta, conta: ContaViewModel, operacao: EstadoOperacaoConta,
                                  repository: DemandaContaRepository) {
    val store = remember { ViewModelStore() }
    DisposableEffect(store) { onDispose { store.clear() } }
    val vm = remember { ViewModelProvider(store, DemandaViewModelFactory(repository))[DemandaViewModel::class.java] }
    val context = LocalContext.current
    val chatDao = remember { DatabaseProvider.getDatabase(context).chatDao() }
    val urlAssistente = BuildConfig.AI_PROXY_URL.ifBlank {
        "http://192.168.101.72:8000/api/v1/assistente"
    }
    val nova = remember { ViewModelProvider(store, NovaDemandaViewModelFactory(
        urlAssistente.takeIf { it.isNotBlank() }?.let { AssistenteHttp(it) },
        chatDao,
        usuario.uid
    ))[NovaDemandaViewModel::class.java] }
    val demandas by repository.demandas.collectAsState(emptyList())
    val pendencias by repository.pendencias.collectAsState(emptyList())
    val legadas by repository.legadas.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    var tela by remember { mutableIntStateOf(1) }
    var selecionada by remember { mutableStateOf<String?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    var excluir by remember { mutableStateOf(false) }
    fun executar(acao: suspend () -> Unit) { scope.launch {
        try { acao(); erro = null }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { erro = "Não foi possível concluir. Seus dados foram preservados; verifique a sincronização e tente novamente." }
    } }
    LaunchedEffect(repository) { executar { repository.limparExpiradas(); repository.sincronizar() } }
    BackHandler(enabled = tela != 1) { tela = if (tela == 3) 2 else 1; selecionada = null }
    if (excluir) AlertDialog(onDismissRequest = { excluir = false }, title = { Text("Excluir esta demanda?") },
        text = { Text("O relato será removido deste dispositivo e a exclusão será sincronizada com a conta. Esta ação não pode ser desfeita.") },
        confirmButton = { TextButton(onClick = {
            excluir = false
            selecionada?.let { id -> executar { check(repository.excluir(id)); selecionada = null; tela = 2 } }
        }) { Text("Confirmar exclusão") } },
        dismissButton = { TextButton(onClick = { excluir = false }) { Text("Manter demanda") } })
    Scaffold(contentWindowInsets = WindowInsets(0,0,0,0), bottomBar = { AppBottomBar(selected = when (tela) { 1 -> 0; 4 -> 1; 2,3 -> 2; else -> 3 },
        onSelect = { conta.limparMensagem(); tela = when (it) { 0 -> 1; 1 -> 4; 2 -> 2; else -> 7 }; selecionada = null }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (tela != 7) MensagemConta(operacao)
            erro?.let { Text(it, Modifier.padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error) }
            when (tela) {
                1 -> TelaInicialCidada(onMinhasDemandas = { tela = 2 }, onCriarDemanda = { tela = 4 },
                    demandasRecentes = demandas, nomeCidadao = usuario.nome.substringBefore(" ").ifBlank { "Cidadão" },
                    onAcompanhar = { tela = 2 }, onPerfil = { tela = 7 })
                2 -> TelaListaDemandas(demandas, { tela = 1 }, { selecionada = it.id; tela = 3 })
                3 -> {
                    val demanda = demandas.firstOrNull { it.id == selecionada }
                    if (demanda == null) { Text("Demanda indisponível nesta conta."); SecondaryButton("Voltar à lista", { tela = 2 }) }
                    else Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f)) { TelaDetalheDemanda(demanda, { tela = 2 }, { resultado -> vm.cancelarDemanda(demanda.id, resultado) }) }
                        SecondaryButton("Excluir demanda", { excluir = true }, Modifier.fillMaxWidth().padding(12.dp))
                    }
                }
                4 -> TelaNovaDemanda(nova, { tela = 1 }) { titulo, descricao, categoria, localizacao, resultado ->
                    vm.registrarDemanda(Demanda(UUID.randomUUID().toString(), titulo, descricao, categoria,
                        Prioridade.MEDIA, StatusDemanda.RECEBIDA, localizacao.ifBlank { null }, System.currentTimeMillis())) { sucesso ->
                        resultado(sucesso)
                        if (sucesso) { nova.limpar(); tela = 2 }
                    }
                }
                7 -> TelaPerfilConta(usuario, conta, operacao, pendencias, legadas, demandas,
                    { executar { repository.sincronizar() } },
                    { ids -> executar { repository.migrar(ids) } },
                    { id, manter -> executar { repository.resolver(id, manter) } })
            }
        }
    }
}