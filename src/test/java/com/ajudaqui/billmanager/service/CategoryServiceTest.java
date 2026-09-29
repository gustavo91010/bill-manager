package com.ajudaqui.billmanager.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import com.ajudaqui.billmanager.entity.Category;
import com.ajudaqui.billmanager.entity.Users;
import com.ajudaqui.billmanager.exception.MsgException;
import com.ajudaqui.billmanager.repository.CategoryRepository;
import com.ajudaqui.billmanager.service.vo.CategoryVO;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.test.context.junit.jupiter.SpringExtension;

@ExtendWith(SpringExtension.class)
public class CategoryServiceTest {

  @InjectMocks
  private CategoryService categoryService;

  @Mock
  private CategoryRepository categoryRepository;

  @Mock
  private UsersService usersService;

  @Captor
  private ArgumentCaptor<Category> categoryCaptor;

  // ─── create ──────────────────────────────────────────────────────────────────

  @Test
  @DisplayName("Deve criar uma categoria com sucesso")
  public void mustCreateCategorySuccessfully() {
    String accessToken = "token-123";
    String name = "moradia";
    Users user = new Users(accessToken);

    when(usersService.findByAccessToken(accessToken)).thenReturn(user);
    when(categoryRepository.findByName(name)).thenReturn(Optional.empty());
    when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

    categoryService.create(accessToken, name);

    verify(categoryRepository).save(categoryCaptor.capture());
    Category saved = categoryCaptor.getValue();

    assertEquals(name, saved.getName());
    assertEquals(user, saved.getUsers());
  }

  @Test
  @DisplayName("Deve lançar exceção ao criar categoria com nome vazio")
  public void mustThrowWhenNameIsEmpty() {
    MsgException ex = assertThrows(MsgException.class,
        () -> categoryService.create("token-123", ""));
    assertEquals("O campo nome não pode ser vazio.", ex.getMessage());
  }

  @Test
  @DisplayName("Deve lançar exceção ao criar categoria com nome nulo")
  public void mustThrowWhenNameIsNull() {
    MsgException ex = assertThrows(MsgException.class,
        () -> categoryService.create("token-123", null));
    assertEquals("O campo nome não pode ser vazio.", ex.getMessage());
  }

  @Test
  @DisplayName("Deve lançar exceção ao criar categoria já existente")
  public void mustThrowWhenCategoryAlreadyExists() {
    String name = "moradia";
    when(categoryRepository.findByName(name))
        .thenReturn(Optional.of(new Category(name)));

    MsgException ex = assertThrows(MsgException.class,
        () -> categoryService.create("token-123", name));
    assertEquals("Categoria já cadastrada", ex.getMessage());
  }

  // ─── findAll ─────────────────────────────────────────────────────────────────

  @Test
  @DisplayName("Deve retornar lista de categorias do usuário")
  public void mustReturnCategoriesForUser() {
    String accessToken = "token-123";
    List<Category> categories = List.of(new Category("moradia"), new Category("saude"));
    when(categoryRepository.findAll(accessToken)).thenReturn(categories);

    List<Category> result = categoryService.findAll(accessToken);

    assertEquals(2, result.size());
    verify(categoryRepository).findAll(accessToken);
  }

  // ─── findByName (com accessToken) ────────────────────────────────────────────

  @Test
  @DisplayName("Deve encontrar categoria pelo nome com permissão válida")
  public void mustFindCategoryByNameWithPermission() {
    String accessToken = "token-123";
    Users user = new Users(accessToken);
    Category category = new Category("moradia", user);

    when(categoryRepository.findByName("moradia")).thenReturn(Optional.of(category));

    Category result = categoryService.findByName(accessToken, "moradia");

    assertEquals("moradia", result.getName());
  }

  @Test
  @DisplayName("Deve lançar exceção ao buscar categoria pelo nome com token incorreto")
  public void mustThrowWhenTokenDoesNotMatchOnFindByName() {
    Users owner = new Users("token-dono");
    Category category = new Category("moradia", owner);

    when(categoryRepository.findByName("moradia")).thenReturn(Optional.of(category));

    MsgException ex = assertThrows(MsgException.class,
        () -> categoryService.findByName("token-outro", "moradia"));
    assertEquals("Solicitação não autorizada", ex.getMessage());
  }

  @Test
  @DisplayName("Deve lançar exceção ao buscar categoria inexistente por nome")
  public void mustThrowWhenCategoryNotFoundByName() {
    when(categoryRepository.findByName("inexistente")).thenReturn(Optional.empty());

    assertThrows(MsgException.class,
        () -> categoryService.findByName("token-123", "inexistente"));
  }

  // ─── findById (com accessToken) ──────────────────────────────────────────────

  @Test
  @DisplayName("Deve encontrar categoria pelo id com permissão válida")
  public void mustFindCategoryByIdWithPermission() {
    String accessToken = "token-123";
    Users user = new Users(accessToken);
    Category category = new Category("moradia", user);

    when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));

    Category result = categoryService.findById(accessToken, 1L);

    assertEquals("moradia", result.getName());
  }

  @Test
  @DisplayName("Deve lançar exceção ao buscar categoria por id com token incorreto")
  public void mustThrowWhenTokenDoesNotMatchOnFindById() {
    Users owner = new Users("token-dono");
    Category category = new Category("moradia", owner);

    when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));

    MsgException ex = assertThrows(MsgException.class,
        () -> categoryService.findById("token-outro", 1L));
    assertEquals("Solicitação não autorizada", ex.getMessage());
  }

  @Test
  @DisplayName("Deve lançar exceção ao buscar categoria inexistente por id")
  public void mustThrowWhenCategoryNotFoundById() {
    when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

    assertThrows(MsgException.class,
        () -> categoryService.findById("token-123", 99L));
  }

  // ─── delete ──────────────────────────────────────────────────────────────────

  @Test
  @DisplayName("Deve deletar categoria com sucesso")
  public void mustDeleteCategorySuccessfully() {
    String accessToken = "token-123";
    Users user = new Users(accessToken);
    Category category = new Category("moradia", user);

    when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));

    String result = categoryService.delete(accessToken, 1L);

    verify(categoryRepository).delete(category);
    assertEquals("Categoria excluida com sucesso.", result);
  }

  @Test
  @DisplayName("Deve lançar exceção ao deletar categoria de outro usuário")
  public void mustThrowWhenDeletingCategoryOfAnotherUser() {
    Users owner = new Users("token-dono");
    Category category = new Category("moradia", owner);

    when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));

    MsgException ex = assertThrows(MsgException.class,
        () -> categoryService.delete("token-invasor", 1L));
    assertEquals("Solicitação não autorizada", ex.getMessage());
    verify(categoryRepository, never()).delete(any());
  }

  // ─── update ──────────────────────────────────────────────────────────────────

  @Test
  @DisplayName("Deve atualizar o nome da categoria com sucesso")
  public void mustUpdateCategoryNameSuccessfully() {
    String accessToken = "token-123";
    Users user = new Users(accessToken);
    Category category = new Category("moradia", user);

    when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));
    when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

    CategoryVO vo = new CategoryVO();
    vo.setName("habitacao");

    Category result = categoryService.update(accessToken, 1L, vo);

    assertEquals("habitacao", result.getName());
  }

  @Test
  @DisplayName("Deve manter nome original quando CategoryVO tem nome vazio no update")
  public void mustKeepOriginalNameWhenVoNameIsEmpty() {
    String accessToken = "token-123";
    Users user = new Users(accessToken);
    Category category = new Category("moradia", user);

    when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));
    when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

    CategoryVO vo = new CategoryVO();
    vo.setName("");

    Category result = categoryService.update(accessToken, 1L, vo);

    assertEquals("moradia", result.getName());
  }

  // ─── findByNameOrRegister ─────────────────────────────────────────────────────

  @Test
  @DisplayName("Deve retornar categoria existente ao chamar findByNameOrRegister")
  public void mustReturnExistingCategoryOnFindByNameOrRegister() {
    String accessToken = "token-123";
    Users user = new Users(accessToken);
    Category existingCategory = new Category("moradia", user);

    when(categoryRepository.findByName("moradia")).thenReturn(Optional.of(existingCategory));

    Category result = categoryService.findByNameOrRegister("moradia", user);

    assertEquals("moradia", result.getName());
    verify(categoryRepository, never()).save(any());
  }

  @Test
  @DisplayName("Deve criar e retornar nova categoria quando não encontrada no findByNameOrRegister")
  public void mustCreateAndReturnNewCategoryWhenNotFoundOnFindByNameOrRegister() {
    String accessToken = "token-123";
    Users user = new Users(accessToken);

    when(categoryRepository.findByName("nova")).thenReturn(Optional.empty());
    when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

    Category result = categoryService.findByNameOrRegister("nova", user);

    assertEquals("nova", result.getName());
    verify(categoryRepository).save(categoryCaptor.capture());
  }

  @Test
  @DisplayName("Deve lançar exceção quando a categoria encontrada pertence a outro usuário")
  public void mustThrowWhenFoundCategoryBelongsToAnotherUser() {
    Users owner = new Users("token-dono");
    Users requester = new Users("token-outro");
    Category category = new Category("moradia", owner);

    when(categoryRepository.findByName("moradia")).thenReturn(Optional.of(category));

    MsgException ex = assertThrows(MsgException.class,
        () -> categoryService.findByNameOrRegister("moradia", requester));
    assertEquals("Solicitação não autorizada", ex.getMessage());
  }
}
