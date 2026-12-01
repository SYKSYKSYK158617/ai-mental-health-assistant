package com.at.study.aimentalhealthassistant.AiService;

import com.at.study.aimentalhealthassistant.DTO.command.ConsultationSessionCreateDTO;
import com.at.study.aimentalhealthassistant.DTO.response.ConsultationMessageResponseDTO;
import com.at.study.aimentalhealthassistant.DTO.response.ConsultationSessionListResponseDTO;
import com.at.study.aimentalhealthassistant.DTO.response.SessionEmotionAnalysisResponseDTO;
import com.at.study.aimentalhealthassistant.DTO.response.SessionsLastMessageResponseDTO;
import com.at.study.aimentalhealthassistant.common.PageResult;
import com.at.study.aimentalhealthassistant.entity.ConsultationMessage;
import com.at.study.aimentalhealthassistant.entity.ConsultationSession;
import com.at.study.aimentalhealthassistant.entity.KnowledgeBaseArticle;
import com.at.study.aimentalhealthassistant.mapper.KnowledgeBaseArticleMapper;
import com.at.study.aimentalhealthassistant.service.ConsultationMessageService;
import com.at.study.aimentalhealthassistant.service.ConsultationSessionService;
import com.at.study.aimentalhealthassistant.util.JwtTokenUtil;
import com.auth0.jwt.interfaces.DecodedJWT;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.ai.vectorstore.redis.RedisVectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PsychologicalSupportService {
    private static final Logger log = LoggerFactory.getLogger(PsychologicalSupportService.class);
    @Autowired
    private ChatMemory chatMemory; //对话记忆管理器

    @Autowired
    @Qualifier("open-ai")
    private ChatClient chatClient;  //OpenAI聊天客户端
    @Autowired
    private ConsultationSessionService consultationSessionService;
    @Autowired
    private ConsultationMessageService consultationMessageService;
    @Autowired
    private KnowledgeBaseArticleMapper knowledgeBaseArticleMapper;

    private final RedisVectorStore redisVectorStore;

    /**
     * 开始会话接口
     * @param userId
     * @param createDTO
     * @return
     */
    public StructOutput.StreamChatSession startSession(Long userId, ConsultationSessionCreateDTO createDTO) {
        //创建数据集的会话记录
        ConsultationSession consultationSession = consultationSessionService.createSession(userId, createDTO);

        //将初始用户数据保存到message
        consultationMessageService.saveUserMessage(consultationSession.getId(), createDTO.getInitialMessage(), null);

        //返回controller层需要的StreamChatSession对象
        //创建会话信息
        String sessionId = "session_" + consultationSession.getId();
        return new StructOutput.StreamChatSession(
                sessionId,
                userId,
                createDTO.getInitialMessage(),
                System.currentTimeMillis(),
                System.currentTimeMillis() + 86400000L, // 24小时后过期
                1,
                "ACTIVE"
        );
    }

    /**
     * 流式聊天接口
     * @param sessionId
     * @param userMessage
     * @return
     */
    public Flux<String> StreamPsychologicalChat(String sessionId, String userMessage, String baseId) {
        //创建响应流
        return Flux.create(sink ->{
            //sink.next("数据1");
            //sink.complete(); // 完成流
            //sink.error(exception)
            Long dbSessionId = extractSessionId(sessionId); //将前端传入的sessionId转换为数据库中的会话ID
            if(dbSessionId == null) {
                sink.error(new RuntimeException("会话ID格式不正确"));
                return;
            }

            //获取当前登录用户的id
            //如何从用户中解析出当前用户的id
            String token = JwtTokenUtil.getCurrentToken();
            DecodedJWT decodedJWT = JwtTokenUtil.verifyToken(token);
            Long userId = decodedJWT.getClaim("userId").asLong();

            //上下文工具类
            Map<String, Object> toolContext = new HashMap<>();
            toolContext.put("userId", userId);  //将用户ID放入上下文中，供工具类使用
            toolContext.put("sessionId", dbSessionId); //将会话ID放入上下文中，供工具类使用

            //是否为初始消息
            boolean isInitialMessage = false;
            //判断是否为初始消息，避免重复保存
            Integer messageCount = consultationMessageService.getMessageCountBySessionId(dbSessionId);
            if(messageCount == 1) {
                //初始数据，直接发布
                ConsultationMessageResponseDTO lastMessage = consultationMessageService.getLastMessageBySessionId(dbSessionId);
                if(lastMessage != null && lastMessage.getSenderType() == 1 && userMessage.equals(lastMessage.getContent())) {
                    isInitialMessage = true;
                }
            }
            if(!isInitialMessage) {
                //保存用户消息到数据库
                consultationMessageService.saveUserMessage(dbSessionId, userMessage, null);
            }

            //进行流式对话
            //生成对话记忆管理ID，用于OpenAI聊天客户端识别会话
            String conversationId = "conversation_" + sessionId;
            //构建系统提示词
            List<Message> userMassages = new ArrayList<>();
            userMassages.add(new UserMessage(userMessage));
            chatMemory.add(conversationId, userMassages); //将用户消息添加到对话记忆中

            // 构建系统提示词
            String systemPrompt = PromptMassage.PSYCHOLOGICAL_SUPPORT_SYSTEM_PROMPT;

            // RAG 检索
            if (baseId != null && !baseId.isEmpty()) {
                List<String> articleIds = knowledgeBaseArticleMapper.selectArticleId(baseId);
                if (articleIds != null && !articleIds.isEmpty()) {
                    // 写入侧（KnowledgeBaseService）metadata 中存的是去连字符的 32 位 hex：
                    // RediSearch TAG 查询里连字符是特殊字符，而 Spring AI 转换器不转义，这里必须与写入侧保持一致
                    Object[] vectorArticleIds = articleIds.stream()
                            .map(id -> id.replace("-", ""))
                            .toArray();
                    // 用 FilterExpressionBuilder 构建过滤表达式，自动正确转换为 RediSearch 的 TAG 查询
                    FilterExpressionBuilder filterBuilder = new FilterExpressionBuilder();
                    Filter.Expression filterExpression = filterBuilder
                            .in("articleId", vectorArticleIds)
                            .build();

                    SearchRequest searchRequest = SearchRequest.builder() // 构建搜索请求
                            .query(userMessage)
                            .topK(5)
                            .filterExpression(filterExpression)
                            .build();
                    List<Document> results = redisVectorStore.similaritySearch(searchRequest); //进行相似度搜索
                    log.info("RAG 检索结果: {}", results);
                    if (results != null && !results.isEmpty()) {
                        String context = results.stream()
                                .map(Document::getText)
                                .collect(Collectors.joining("\n\n"));
                        // 把 context 追加到系统提示词末尾
                        systemPrompt = systemPrompt + "\n\n以下是你专属知识库中的参考内容，请结合这些内容回答用户问题：\n" + context + "\n\n【输出】\n" +
                                "                                              如果没有查到，请回复：不知道。\n" +
                                "                                              如果查到，请回复具体的内容。不相关的近似内容不必提到。";
                        log.info("RAG 检索到的上下文: {}", context);
                    }
                }
            }

            // 统一构建 prompt（不管有没有 RAG，结构一致）
            Prompt prompt = new Prompt(List.of(new SystemMessage(systemPrompt)));
            //用于存储AI返回的内容
            StringBuilder fullResponse = new StringBuilder();
            //使用chatClient发送消息到OpenAI
             chatClient.prompt(prompt)   //设置系统提示词
                    .user(userMessage)
                    .advisors(advisorSpec -> advisorSpec.param(ChatMemory.CONVERSATION_ID, conversationId)) //设置会话ID

                     .toolContext(toolContext) // 这个方法接受的确实是 Map

                    .stream()
                    .content() //获取流式响应的内容
                    .doOnNext(Fragment -> {
                        //将AI返回的内容保存到fullResponse中
                        fullResponse.append(Fragment);
                        sink.next(Fragment);   //数据发布到流 ，用于前端实时显示
                    })
                    .doOnComplete(() -> {
                        //将AI返回的内容保存到数据库
                        String completeRes = fullResponse.toString();
                        //将AI的内容保存到数据库
                        consultationMessageService.saveAimessage(dbSessionId, completeRes, "openai");
                        //将AI返回的内容发送到记忆体
                        List<Message> aiMessages = new ArrayList<>();
                        aiMessages.add(new AssistantMessage(completeRes));
                        chatMemory.add(conversationId, aiMessages);
                        //完成流
                        sink.complete();
                    })
                    .doOnError(error -> {
                        sink.error(error);
                    })
                    .subscribe();  //订阅并启动流
        });
    }

    /**
     * 获取会话消息列表
     * @param sessionId
     * @return
     */
    public List<ConsultationSessionListResponseDTO> getSessionList(String sessionId) {
        List<ConsultationMessage> messages = consultationMessageService.getSessionList(sessionId);
        List<ConsultationSessionListResponseDTO> responseList = new ArrayList<>();
        for(ConsultationMessage message : messages) {
            ConsultationSessionListResponseDTO responseDTO = ConsultationSessionListResponseDTO.builder()
                    .id(message.getId())
                    .sessionId(message.getSessionId())
                    .senderType(message.getSenderType())
                    .senderTypeDesc(message.getSenderTypeDesc())
                    .messageType(message.getMessageType())
                    .messageTypeDesc(message.getMessageTypeDesc())
                    .content(message.getContent())
                    .aiModel(message.getAiModel())
                    .createdAt(message.getCreatedAt())
                    .contentLength(message.getContent().length())
                    .contentPreview(message.getContent())
                    .build();

            responseList.add(responseDTO);

        }
        return responseList;
    }

    /**
     * 分页查询会话最后一条消息
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @return
     */
    public PageResult<SessionsLastMessageResponseDTO> pageQuerySessionsLastMessage(String pageNum, String pageSize, boolean queryAllUser) {
        int pn = Integer.parseInt(pageNum);
        int ps = Integer.parseInt(pageSize);
        return consultationSessionService.pageQuerySessionsLastMessage(pn, ps, queryAllUser);
    }

    public void deleteSession(String sessionId) {
        Long dbSessionId = Long.parseLong(sessionId);
        if(dbSessionId == null) {
            throw new RuntimeException("会话ID格式不正确");
        }
        consultationSessionService.deleteSession(dbSessionId);
    }

    //获取参数中的sessionId
    public Long extractSessionId(String sessionId) {
        if(sessionId != null && sessionId.startsWith("session_")) {
            String idStr = sessionId.substring ("session_".length());
            return Long.parseLong(idStr);
        }
        return null;
    }

    private static final String ragPROMPT = """
                                              基于上下文的知识库内容回答问题：
                                              【上下文】
                                              {context}
                                              
                                              【问题】
                                              {question}
                                              
                                              【输出】
                                              如果没有查到，请回复：不知道。
                                              如果查到，请回复具体的内容。不相关的近似内容不必提到。
                                              """;
}
