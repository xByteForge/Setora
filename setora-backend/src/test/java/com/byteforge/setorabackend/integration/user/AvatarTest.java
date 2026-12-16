package com.byteforge.setorabackend.integration.user;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.byteforge.setorabackend.integration.AbstractTest;
import com.byteforge.setorabackend.user.UserRole;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

class AvatarTest extends AbstractTest {

    private static final String URL = "/api/avatar";

    private byte[] createPng() throws Exception {
        BufferedImage image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        ImageIO.write(image, "png", output);

        return output.toByteArray();
    }

    private AuthenticatedUser createUser() throws Exception {
        String unique = UUID.randomUUID().toString();

        return registerAndLogin("avatar-" + unique + "@example.com", "!Password123", UserRole.CLIENT);
    }

    @Test
    void shouldUploadAvatar() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", MediaType.IMAGE_PNG_VALUE, createPng());

        mockMvc.perform(authedMultipart(multipart(URL + "/upload").file(file)))
                .andExpect(status().isOk())
                .andExpect(content().string("Upload successful"));
    }

    @Test
    void shouldRetrieveUploadedAvatar() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", MediaType.IMAGE_PNG_VALUE, createPng());

        mockMvc.perform(authedMultipart(multipart(URL + "/upload").file(file))).andExpect(status().isOk());

        mockMvc.perform(authed(get(URL + "/" + admin.id())))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_PNG))
                .andExpect(result -> {
                    byte[] response = result.getResponse().getContentAsByteArray();

                    assertTrue(response.length > 0);

                    BufferedImage image = ImageIO.read(new ByteArrayInputStream(response));

                    assertNotNull(image);
                    assertEquals(100, image.getWidth());
                    assertEquals(100, image.getHeight());
                });
    }

    @Test
    void shouldReturnNotFoundWhenUserHasNoAvatar() throws Exception {
        AuthenticatedUser user = createUser();

        mockMvc.perform(authed(get(URL + "/" + user.id()))).andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectUploadWithoutFile() throws Exception {
        mockMvc.perform(authedMultipart(multipart(URL + "/upload"))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectEmptyFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", MediaType.IMAGE_PNG_VALUE, new byte[0]);

        mockMvc.perform(authedMultipart(multipart(URL + "/upload").file(file))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectUnsupportedFileFormat() throws Exception {
        MockMultipartFile file =
                new MockMultipartFile("file", "avatar.txt", MediaType.TEXT_PLAIN_VALUE, "not an image".getBytes());

        mockMvc.perform(authedMultipart(multipart(URL + "/upload").file(file))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectMalformedImage() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "avatar.png", MediaType.IMAGE_PNG_VALUE, "invalid image content".getBytes());

        mockMvc.perform(authedMultipart(multipart(URL + "/upload").file(file))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectFileLargerThanMaximumSize() throws Exception {
        MockMultipartFile file =
                new MockMultipartFile("file", "avatar.png", MediaType.IMAGE_PNG_VALUE, new byte[2 * 1024 * 1024 + 1]);

        mockMvc.perform(authedMultipart(multipart(URL + "/upload").file(file))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectMalformedUserId() throws Exception {
        mockMvc.perform(authed(get(URL + "/abc"))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectInvalidUserId() throws Exception {
        mockMvc.perform(authed(get(URL + "/-1"))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectNonexistentUser() throws Exception {
        mockMvc.perform(authed(get(URL + "/999999999"))).andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectUnauthenticatedUpload() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", MediaType.IMAGE_PNG_VALUE, createPng());

        mockMvc.perform(multipart(URL + "/upload").file(file)).andExpect(status().isUnauthorized());
    }
}
